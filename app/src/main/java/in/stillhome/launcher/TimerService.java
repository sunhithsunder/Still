package in.stillhome.launcher;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.os.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;
import java.time.ZonedDateTime;

/** All callbacks run on the service's main looper. Only timed packages are retained. */
public class TimerService extends AccessibilityService {
    static boolean running;
    static String pending;
    static long pendingAt;
    private Timers t;
    private String current;
    private long last=-1;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private PowerManager power;
    private KeyguardManager keyguard;
    private boolean registered;
    private final Runnable checkpoint=()->{
        if(!unlocked())pause();
        else account(true);
    };
    private final BroadcastReceiver screen=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(Intent.ACTION_SCREEN_OFF.equals(i.getAction()))pause();
            else if(current!=null && last<0 && unlocked())start();
        }
    };
    @Override protected void onServiceConnected(){
        t=new Timers(this);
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
        running=true;
    }
    private boolean unlocked(){return power.isInteractive()&&!keyguard.isKeyguardLocked();}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(t==null || event.getEventType()!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                event.getPackageName()==null || !unlocked())return;
        String pkg=event.getPackageName().toString();
        if(pkg.equals(current)){
            if(last<0)start();
            return;
        }
        pause();
        current=t.limit(pkg)>0?pkg:null;
        if(current!=null)start();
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
    private void account(boolean enforce){
        if(current==null || last<0)return;
        int min=t.limit(current);
        if(min==0){current=null;last=-1;return;}
        long now=SystemClock.elapsedRealtime();
        ZonedDateTime wall=ZonedDateTime.now();
        int reset=t.p.getInt("reset",0);
        long delta=Budget.interval(last,now,wall,reset);
        last=now;
        Budget b=t.state(current);
        long before=b.remaining(min);
        b.tick(Budget.day(wall,reset),delta,true);
        if(delta>0)t.save(current,b);
        if(!enforce)return;
        long left=b.remaining(min);
        int choice=t.p.getInt("warn",1);
        long threshold=choice==1?Budget.MINUTE:choice==2?5*Budget.MINUTE:0;
        if(left==0){
            pending=current;pendingAt=now;
            if(performGlobalAction(GLOBAL_ACTION_HOME)){
                current=null;last=-1;
            }else{
                pending=null;
                handler.postDelayed(checkpoint,1000);
            }
            return;
        }
        if(before>threshold && left<=threshold)
            Toast.makeText(this,threshold==Budget.MINUTE?"One minute left":"Five minutes left",Toast.LENGTH_SHORT).show();
        handler.postDelayed(checkpoint,Budget.nextCheck(left,threshold));
    }
    @Override public void onInterrupt(){}
    @Override public void onDestroy(){
        pause();
        if(registered)unregisterReceiver(screen);
        running=false;pending=null;current=null;
        super.onDestroy();
    }
}