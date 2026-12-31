package in.stillhome.launcher;

import android.app.*;
import android.content.*;
import android.hardware.biometrics.BiometricPrompt;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

final class Guard {
    final Home h;
    final SharedPreferences p;
    static final int AUTH=612;
    boolean unlocked,authenticating;
    CancellationSignal cancel;
    Runnable after;
    Guard(Home home){h=home;p=h.p;}
    boolean strict(){return h.on("strict",false) && h.profiles.store.expires()>System.currentTimeMillis();}
    boolean needs(String page){
        if(page.equals("Home")||page.equals("All apps")||page.equals("Time")||page.equals("Welcome"))return false;
        return h.on("secureSettings",false) || h.on("secureHidden",false) &&
            Arrays.asList("Privacy","Hidden apps","Apps","Backup and restore","Advanced","Profile","App timers",
                "Shared timer","Shared timers","Add timer","Timer","Ignore history","Screen time","Profiles","App order","Gestures","Reset sections").contains(page) || page.equals("App") && h.on("secureHidden",false) && h.on("hide:"+h.route().arg,false);
    }
    boolean route(String page,String arg){
        if(strict() && (page.contains("timer")||page.equals("Timer")||page.equals("Ignore settings")||
            page.equals("Strict focus")||page.equals("Backup and restore")||page.equals("Profiles")||page.equals("Profile")||
            page.equals("Advanced")||page.equals("Daily schedule")||page.equals("Block schedule"))){
            h.confirm("Strict focus is active","Timer and profile changes are locked until focus ends. End focus now for emergency access?",
                "End focus",this::end);return true;
        }
        if(!unlocked && (needs(page)||page.equals("App")&&h.on("secureHidden",false)&&h.on("hide:"+arg,false))){
            prompt(()->h.go(page,arg));return true;
        }
        return false;
    }
    void end(){
        p.edit().remove("temp").remove("expires").apply();h.profiles.sync(false);h.root();h.say("Focus ended");
    }
    void done(boolean success){
        Runnable then=after;after=null;authenticating=false;cancel=null;
        if(success && then!=null){unlocked=true;then.run();}
    }
    void credential(){
        Intent intent=h.getSystemService(KeyguardManager.class).createConfirmDeviceCredentialIntent("Unlock Still","Confirm your screen lock");
        if(intent==null){done(false);h.say("Set a screen lock first");return;}
        try{h.startActivityForResult(intent,AUTH);}catch(RuntimeException e){done(false);h.say("Unlock unavailable");}
    }
    void prompt(Runnable job){
        if(authenticating)return;
        if(!h.getSystemService(KeyguardManager.class).isDeviceSecure()){h.say("Set up an Android screen lock first");return;}
        authenticating=true;after=job;
        if(Build.VERSION.SDK_INT>=28)try{biometrics();return;}catch(RuntimeException ignored){}
        credential();
    }
    @android.annotation.TargetApi(28)
    void biometrics(){
        BiometricPrompt.Builder b=new BiometricPrompt.Builder(h).setTitle("Unlock Still");
        if(Build.VERSION.SDK_INT>=29)b.setDeviceCredentialAllowed(true);
        else b.setNegativeButton("Use screen lock",h.getMainExecutor(),(dialog,i)->credential());
        cancel=new CancellationSignal();
        b.build().authenticate(cancel,h.getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
            @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){done(true);}
            @Override public void onAuthenticationError(int code,CharSequence message){
                if(h.isDestroyed()||!authenticating)return;
                if(code==5||code==10||code==13)done(false);
                else credential();
            }
        });
    }
    void protect(String title,String key){
        boolean on=h.on(key,false);
        h.row(title,on?"On":"Off",()->prompt(()->{p.edit().putBoolean(key,!on).apply();h.redraw();}));
    }
    void privacy(){
        h.hint("Use your Android biometrics or screen lock. Access lasts until you leave Still or return Home. Android 8 uses the screen lock.");
        protect("Lock Settings","secureSettings");
        protect("Protect hidden apps","secureHidden");
        h.hint("Hidden apps are protected inside Still. Other launchers, notifications, Android Settings and Recents can still expose them. Protecting hidden apps also protects lists and backups that can reveal their names.");
        h.link("Backup and restore",()->h.go("Backup and restore"));
    }
    void focus(){
        h.toggle("Lock changes during focus","strict",false);
        h.hint("Start temporary focus in Profiles to lock timers and profile changes until the session ends. Emergency access can end it early.");
        h.choice("Wait before deleting a timer","deleteDelay",new String[]{"Off","10 seconds","30 seconds","60 seconds"},0);
        h.choice("Hold Ignore","holdIgnore",new String[]{"Off","1 second","2 seconds","3 seconds"},0);
        h.toggle("Emergency access","emergency",false);
        h.hint("Emergency access grants five minutes even after your Ignore allowance is used. It counts towards your usage.");
        h.link("Choose app reminders",()->h.go("Apps"));
        h.hint("Choose an app and set an opening message. Reminders appear when opening it through Still.");
        h.link("Start a session",()->h.go("Profiles"));
    }
    void deletion(Runnable job){
        int sec=new int[]{0,10,30,60}[h.num("deleteDelay",0)];
        if(sec==0){job.run();return;}
        AlertDialog d=new AlertDialog.Builder(h,h.dialogStyle).setTitle("Delete timer rules?")
            .setMessage("The selected rules stay active while you wait.").setNegativeButton("Cancel",null)
            .setPositiveButton("Delete",(dialog,i)->{if(!strict())job.run();}).create();
        h.modal=d;d.show();Button button=d.getButton(AlertDialog.BUTTON_POSITIVE);
        button.setEnabled(false);
        CountDownTimer timer=new CountDownTimer(sec*1000L,250){
            public void onTick(long left){button.setText("Delete in "+((left+999)/1000)+"s");}
            public void onFinish(){button.setText("Delete");button.setEnabled(true);}
        }.start();
        d.setOnDismissListener(dialog->timer.cancel());
    }
    void hold(TextView v,Runnable action){
        int seconds=h.num("holdIgnore",0);
        if(seconds==0){h.action(v,action);return;}
        String label="Hold Ignore · "+seconds+"s";v.setText(label);
        Runnable release=()->{if(v.isPressed()&&v.isAttachedToWindow()&&h.active){v.setPressed(false);action.run();}};
        h.action(v,()->h.confirm("Ignore for extra time?","Confirm to request an extension.","Ignore",action));
        v.setOnTouchListener((view,event)->{
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:v.getParent().requestDisallowInterceptTouchEvent(true);v.setPressed(true);v.postDelayed(release,seconds*1000L);break;
                case MotionEvent.ACTION_MOVE:
                    if(event.getX()>=0&&event.getY()>=0&&event.getX()<view.getWidth()&&event.getY()<view.getHeight())break;
                default:v.setPressed(false);v.removeCallbacks(release);break;
            }
            return true;
        });
    }
}
