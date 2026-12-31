package in.stillhome.launcher;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.*;
import android.os.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;
import java.time.ZonedDateTime;

/** All callbacks run on the main looper. No view contents are requested. */
public class TimerService extends AccessibilityService {
    static boolean running;
    private static TimerService live;
    static boolean shortcut(boolean lock){
        TimerService s=live;
        if(s==null||lock&&Build.VERSION.SDK_INT<28)return false;
        return s.performGlobalAction(lock?GLOBAL_ACTION_LOCK_SCREEN:GLOBAL_ACTION_NOTIFICATIONS);
    }
    static String pending;
    static long pendingAt;
    private Timers t;
    private String current,foreground,visitProfile;
    private ProfileStore profiles;
    private final Runnable transition=()->{
        if(!unlocked())return;
        if(syncProfile() && foreground!=null)begin(foreground);
        arm();
    };
    private void arm(){
        handler.removeCallbacks(transition);
        if(foreground==null)return;
        long next=profiles.next(ZonedDateTime.now());
        if(next!=Long.MAX_VALUE)handler.postDelayed(transition,Math.max(50,next-System.currentTimeMillis()+20));
    }
    private boolean syncProfile(){
        String next=profiles.target(ZonedDateTime.now());
        if(next.equals(profiles.active()) && (current==null || next.equals(visitProfile)))return false;
        pause();finishVisit();
        profiles.switchTo(next);return true;
    }
    private boolean entered,registered;
    private long last=-1;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private PowerManager power;
    private KeyguardManager keyguard;
    private final Runnable checkpoint=()->{
        if(!unlocked())pause();
        else account(true);
    };
    private final BroadcastReceiver screen=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){pause();handler.removeCallbacks(transition);}
            else{
                if(Intent.ACTION_USER_PRESENT.equals(i.getAction()) && t.p.getBoolean("stats",false))
                    t.journal.add(Journal.UNLOCK,t.today(),"",1);
                if(unlocked()){
                    if(syncProfile() && foreground!=null)begin(foreground);
                    else if(current!=null && last<0)start();
                    arm();
                }
            }
        }
    };
    @Override protected void onServiceConnected(){
        t=new Timers(this);profiles=new ProfileStore(t.p);profiles.sync();
        power=getSystemService(PowerManager.class);
        keyguard=getSystemService(KeyguardManager.class);
        IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_SCREEN_ON);
        if(!registered) {
            if(Build.VERSION.SDK_INT>=33) registerReceiver(screen,f,RECEIVER_NOT_EXPORTED);
            else registerReceiver(screen,f);
            registered=true;
        }
        live=this;running=true;
    }
    private boolean unlocked(){return power.isInteractive()&&!keyguard.isKeyguardLocked();}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(t==null || event.getEventType()!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                event.getPackageName()==null || !unlocked())return;
        String pkg=event.getPackageName().toString();
        syncProfile();
        foreground=!t.exempt.contains(pkg) && (t.p.getBoolean("auto",false) || profiles.expires()>System.currentTimeMillis())?pkg:null;
        arm();
        if(pkg.equals(current)){
            if(last<0)start();
            return;
        }
        pause();finishVisit();
        begin(pkg);
    }
    private void begin(String pkg){
        if(t.exempt.contains(pkg))return;
        visitProfile=profiles.active();
        boolean timed=t.timed(pkg);
        if(!timed && (!t.p.getBoolean("stats",false) ||
                getPackageManager().getLaunchIntentForPackage(pkg)==null))return;
        current=pkg;
        if(timed && t.blocked(pkg)){interruptVisit();return;}
        t.enter(pkg);entered=true;start();
    }
    private void start(){
        last=SystemClock.elapsedRealtime();
        account(true);
    }
    private void pause(){
        handler.removeCallbacks(checkpoint);
        if(current!=null && last>=0)account(false);
        last=-1;
    }
    private void finishVisit(){
        if(current!=null && t.p.getBoolean("notify",false))getSystemService(NotificationManager.class).cancel(303);
        if(entered && current!=null && profiles.active().equals(visitProfile))t.leave(current);
        current=null;entered=false;last=-1;
    }
    private void interruptVisit(){
        pending=current;pendingAt=SystemClock.elapsedRealtime();t.hit(current);
        if(performGlobalAction(GLOBAL_ACTION_HOME))finishVisit();
        else{
            pending=null;
            handler.postDelayed(checkpoint,1000);
        }
    }
    private void account(boolean enforce){
        if(current==null || !profiles.active().equals(visitProfile))return;
        if(!entered){
            if(enforce && t.blocked(current))interruptVisit();
            else if(enforce){t.enter(current);entered=true;start();}
            return;
        }
        if(last<0)return;
        long now=SystemClock.elapsedRealtime();
        ZonedDateTime wall=ZonedDateTime.now();
        int reset=t.n("reset");
        long delta=Budget.interval(last,now,wall,reset);
        last=now;
        boolean timed=t.timed(current);
        Policy.Gate before=timed?t.policy(current,wall).evaluate(true):new Policy.Gate();
        t.charge(current,delta,Budget.day(wall,reset));
        if(!enforce)return;
        if(!timed && !t.p.getBoolean("stats",false)){finishVisit();return;}
        Policy rule=timed?t.policy(current,wall):new Policy();
        Policy.Gate result=rule.evaluate(true);
        if(result.blocked()){interruptVisit();return;}
        int choice=t.p.getInt("warn",1);
        long threshold=new long[]{0,1,5,10,15}[choice]*Policy.MIN;
        if(before.left>threshold && result.left<=threshold && before.reason==result.reason){
            String name="App";
            try{name=getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(current,0)).toString();}
            catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
            warn(name,threshold/Policy.MIN);
        }
        long delay=Budget.nextCheck(result.left,threshold);
        if(!rule.paused && rule.pass==0)delay=Math.min(delay,rule.scheduled);
        handler.postDelayed(checkpoint,Math.max(1,delay));
    }
    private void warn(String name,long minutes){
        String msg=minutes+" min left";
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(t.p.getBoolean("notify",false) && nm.areNotificationsEnabled()){
            try{
                String channel="timer-warnings";
                nm.createNotificationChannel(new NotificationChannel(channel,"Timer warnings",
                    NotificationManager.IMPORTANCE_LOW));
                if(nm.getNotificationChannel(channel).getImportance()==NotificationManager.IMPORTANCE_NONE)return;
                nm.notify(303,new Notification.Builder(this,channel).setSmallIcon(R.drawable.timer_alert)
                    .setContentTitle(name).setContentText(msg).setVisibility(Notification.VISIBILITY_SECRET)
                    .setTimeoutAfter(30000).setOnlyAlertOnce(true).build());
                return;
            }catch(SecurityException denied){/* Permission changed while the app was open. */}
        }
        Toast.makeText(this,name+" · "+msg,Toast.LENGTH_SHORT).show();
    }
    @Override public void onInterrupt(){}
    @Override public void onDestroy(){
        pause();finishVisit();
        handler.removeCallbacks(transition);
        if(registered)unregisterReceiver(screen);
        running=false;pending=null;live=null;
        super.onDestroy();
    }
}