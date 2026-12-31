package in.stillhome.launcher;

import android.app.NotificationManager;
import android.content.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.*;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.*;

final class Music {
    final Home h;
    final ComponentName component;
    final MediaSessionManager manager;
    MediaController player;
    LinearLayout panel;
    boolean listening;
    MediaSession.Token pausedHere;
    final MediaSessionManager.OnActiveSessionsChangedListener listener=sessions->refresh();
    final MediaController.Callback callback=new MediaController.Callback(){
        @Override public void onMetadataChanged(MediaMetadata m){draw();}
        @Override public void onPlaybackStateChanged(PlaybackState s){refresh();}
        @Override public void onSessionDestroyed(){refresh();}
    };
    Music(Home home){
        h=home;component=new ComponentName(h,PlayerAccess.class);
        manager=h.getSystemService(MediaSessionManager.class);
    }
    boolean granted(){
        if(manager==null)return false;
        if(android.os.Build.VERSION.SDK_INT>=27)
            return h.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(component);
        try{manager.getActiveSessions(component);return true;}catch(SecurityException denied){return false;}
    }
    void settings(){
        h.toggle("Music controls","music",false);
        if(h.on("music",false) || granted()){
            h.row("Media access",granted()?"Granted":"Set up",()->{
                if(granted())access();
                else h.confirm("Allow music controls?",
                    "Android requires notification access to list active media sessions. This is a broad system permission. Still uses track information and playback controls only. It does not read or store notification text. You can revoke access in Android Settings.",
                    "Open settings",this::access);
            });
            h.hint("Shows the active track and text controls on Home. Android access is separate from the visibility switch.");
        }
    }
    void access(){h.external(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
    void attach(){
        if(!h.on("music",false) || !granted() || manager==null)return;
        panel=h.col();h.add(panel);
        try{
            manager.addOnActiveSessionsChangedListener(listener,component,h.handler);
            listening=true;refresh();
        }catch(SecurityException denied){detach();}
    }
    void detach(){
        if(listening){
            try{manager.removeOnActiveSessionsChangedListener(listener);}catch(RuntimeException ignored){}
        }
        listening=false;
        if(player!=null)player.unregisterCallback(callback);
        player=null;panel=null;
    }
    void refresh(){
        if(panel==null || !h.active)return;
        MediaController pick=null;
        try{
            for(MediaController c:manager.getActiveSessions(component)){
                PlaybackState s=c.getPlaybackState();
                if(s==null)continue;
                if(s.getState()==PlaybackState.STATE_PLAYING){pick=c;break;}
                if(s.getState()==PlaybackState.STATE_PAUSED && c.getSessionToken().equals(pausedHere))pick=c;
            }
            if(player==null||pick==null||!player.getSessionToken().equals(pick.getSessionToken())){
                if(player!=null)player.unregisterCallback(callback);
                player=pick;
                if(player!=null)player.registerCallback(callback,h.handler);
            }
            draw();
        }catch(RuntimeException denied){panel.setVisibility(View.GONE);detach();}
    }
    String meta(MediaMetadata m,String key){
        CharSequence s=m==null?null:m.getText(key);
        return s==null?"":s.toString().trim();
    }
    TextView line(String text,int size,int colour){
        TextView v=new TextView(h);h.ink(v,text,size,colour);
        v.setSingleLine(true);v.setEllipsize(TextUtils.TruncateAt.END);
        v.setGravity(h.align|Gravity.CENTER_VERTICAL);panel.addView(v,new LinearLayout.LayoutParams(-1,-2));
        return v;
    }
    void draw(){
        if(panel==null)return;
        panel.removeAllViews();panel.setVisibility(View.GONE);
        if(player==null)return;
        try{
            PlaybackState s=player.getPlaybackState();
            if(s==null)return;
            boolean playing=s.getState()==PlaybackState.STATE_PLAYING;
            if(!playing && !player.getSessionToken().equals(pausedHere))return;
            MediaMetadata m=player.getMetadata();
            String title=meta(m,MediaMetadata.METADATA_KEY_TITLE),artist=meta(m,MediaMetadata.METADATA_KEY_ARTIST);
            if(title.isEmpty())title=meta(m,MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
            if(title.isEmpty())title=h.label(player.getPackageName());
            panel.setPadding(0,h.dp(18),0,0);
            line(title,18,h.fg);
            if(!artist.isEmpty())line(artist,14,h.dim).setPadding(0,h.dp(5),0,0);
            LinearLayout buttons=new LinearLayout(h);
            buttons.setGravity(h.align);panel.addView(buttons,new LinearLayout.LayoutParams(-1,-2));
            long mask=s.getActions();
            if((mask&PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0)button(buttons,"Previous",0);
            if((mask&(PlaybackState.ACTION_PLAY_PAUSE|(playing?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY)))!=0)
                button(buttons,playing?"Pause":"Play",playing?1:2);
            if((mask&PlaybackState.ACTION_SKIP_TO_NEXT)!=0)button(buttons,"Next",3);
            panel.setVisibility(View.VISIBLE);
        }catch(RuntimeException ignored){panel.setVisibility(View.GONE);}
    }
    void button(LinearLayout parent,String title,int cmd){
        TextView v=new TextView(h);h.ink(v,title,15,h.accent);
        v.setGravity(Gravity.CENTER);v.setMinHeight(h.dp(48));
        v.setSingleLine(true);v.setAutoSizeTextTypeUniformWithConfiguration(10,15,1,2);
        parent.addView(v,new LinearLayout.LayoutParams(0,-2,1));
        h.action(v,()->{
            if(player==null)return;
            try{
                MediaController.TransportControls remote=player.getTransportControls();
                if(cmd==0)remote.skipToPrevious();
                if(cmd==1){pausedHere=player.getSessionToken();remote.pause();}
                if(cmd==2)remote.play();
                if(cmd==3)remote.skipToNext();
            }catch(RuntimeException ignored){h.say("Player unavailable");}
        });
    }
}
