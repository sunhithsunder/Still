package in.stillhome.launcher;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.os.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

public class TimerService extends AccessibilityService {
    static boolean running;
    static String pending;
    static long pendingAt;
    private Timers t;
    private String current;
    private long last;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private PowerManager power;
    private KeyguardManager keyguard;
    private boolean registered, warned;
    private final BroadcastReceiver screen=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                update(false); handler.removeCallbacks(clock);
            } else if(current!=null) {
                last=SystemClock.elapsedRealtime(); handler.removeCallbacks(clock); clock.run();
            }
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
        if(pkg.equals(current))return;
        handler.removeCallbacks(clock);
        update(false);
        current=t.limit(pkg)>0?pkg:null;
        last=SystemClock.elapsedRealtime();
        warned=false;
        if(current!=null)clock.run();
    }
    private final Runnable clock=new Runnable(){
        @Override public void run(){
            if(current==null || !unlocked())return;
            update(true);
            if(current!=null)handler.postDelayed(this,1000);
        }
    };
    private void update(boolean enforce){
        if(current==null)return;
        int min=t.limit(current);
        if(min==0){current=null;return;}
        long now=SystemClock.elapsedRealtime();
        Budget b=t.state(current);
        long before=b.remaining(min);
        b.tick(t.today(),Math.min(2500,now-last),unlocked());
        last=now;
        t.save(current,b);
        long left=b.remaining(min);
        long threshold=new long[]{0,60000,300000}[t.p.getInt("warn",1)];
        if(enforce && left==0 && unlocked()){
            pending=current; pendingAt=now;
            if(performGlobalAction(GLOBAL_ACTION_HOME)) current=null;
            else pending=null;
        }else if(enforce && !warned && threshold>0 && before>threshold && left<=threshold){
            warned=true;
            Toast.makeText(this,threshold==60000?"One minute left":"Five minutes left",Toast.LENGTH_SHORT).show();
        }
    }
    @Override public void onInterrupt(){}
    @Override public void onDestroy(){
        handler.removeCallbacks(clock);
        if(registered)unregisterReceiver(screen);
        running=false;pending=null;
        super.onDestroy();
    }
}
