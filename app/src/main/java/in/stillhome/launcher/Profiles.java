package in.stillhome.launcher;

import android.app.TimePickerDialog;
import android.content.SharedPreferences;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class Profiles {
    final Home h;
    final SharedPreferences p;
    final ProfileStore store;
    String viewed;
    Profiles(Home home){
        h=home;p=h.p;store=new ProfileStore(p);viewed=store.active();
    }
    final Runnable alarm=this::onAlarm;
    void onAlarm(){if(h.active)sync(true);}
    void schedule(){
        h.handler.removeCallbacks(alarm);
        if(!h.active)return;
        long next=store.next(ZonedDateTime.now());
        if(next!=Long.MAX_VALUE)h.handler.postDelayed(alarm,Math.max(50,next-System.currentTimeMillis()+20));
    }
    boolean sync(boolean show){
        store.sync();
        boolean changed=!viewed.equals(store.active());
        schedule();
        if(changed){
            viewed=store.active();
            if(h.modal!=null)h.modal.dismiss();
            if(h.loaded)h.indexApps();
            h.query="";
            if(h.stack.size()>1)h.stack.subList(1,h.stack.size()).clear();
            h.route().scroll=0;
            if(show){h.render();h.say(store.name(viewed));}
        }
        return changed;
    }
    void activate(String id,int minutes){
        store.select(id,minutes);sync(false);h.root();
        h.say(store.name(id)+(minutes>0?" · "+minutes+" min":""));
    }
    void quick(){
        List<String> ids=store.ids();
        String[] options=new String[ids.size()+1];
        for(int i=0;i<ids.size();i++)options[i]=store.name(ids.get(i));
        options[ids.size()]="Manage profiles";
        h.menu("Switch profile",options,ids.indexOf(store.active()),i->{
            if(i==ids.size())h.go("Profiles");else activate(ids.get(i),0);
        });
    }
    void create(String source){
        h.input(source==null?"New profile":"Duplicate profile","",false,s->{
            if(!valid(s,null))return false;
            String id=store.create(s,source);
            h.go("Profile",id);return true;
        });
    }
    boolean valid(String title,String self){
        if(title.isEmpty())return false;
        for(String id:store.ids())if(!id.equals(self)&&store.name(id).equalsIgnoreCase(title))return false;
        return true;
    }
    void list(){
        String id=store.active();
        h.text(store.name(id),24,h.accent);
        if(store.expires()>System.currentTimeMillis()){
            String end=Instant.ofEpochMilli(store.expires()).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("EEE HH:mm"));
            h.hint("Temporary focus until "+end);
            h.link("End focus now",()->{
                p.edit().remove("temp").remove("expires").apply();
                sync(false);h.root();
            });
        }else h.hint("Your current favourites, hidden apps and timer rules belong to this profile.");
        h.link("Switch profile",this::quick);
        h.section("Profiles");
        for(String key:store.ids())h.row(store.name(key),key.equals(id)?"Active":summary(key),()->h.go("Profile",key));
        h.link("Create profile",()->create(null));
        h.section("Automation");
        boolean auto=h.on("auto",false);
        h.row("Follow schedules",auto?"On":"Off",()->{
            p.edit().putBoolean("auto",!auto).remove("manualUntil").apply();
            if(!sync(true))h.redraw();
        });
        if(auto){
            h.hint("Outside scheduled hours Still uses "+store.name(p.getString("base",ProfileStore.DEFAULT))+". The most recent start wins overlaps. A manual switch takes priority until the next schedule change.");
            if(p.getLong("manualUntil",0)>System.currentTimeMillis())
                h.link("Resume automation",()->{p.edit().remove("manualUntil").apply();if(!sync(true))h.redraw();});
        }
        h.link("Set switching gesture",()->h.go("Gestures"));
    }
    String summary(String id){
        return h.num("days."+id,0)==0?"":h.wellbeing.clock(h.num("from."+id,540))+" – "+h.wellbeing.clock(h.num("to."+id,1020));
    }
    void detail(String id){
        if(!store.ids().contains(id)){h.hint("Profile unavailable");return;}
        boolean active=store.active().equals(id);
        h.text(store.name(id),26,h.accent);
        if(!active)h.link("Use this profile",()->activate(id,0));
        else h.hint("Active now");
        h.link("Start temporary focus",()->h.wellbeing.number("Focus minutes",30,1,1440,m->activate(id,m)));
        h.row("Schedule",summary(id).isEmpty()?"Off":summary(id),()->h.go("Profile schedule",id));
        h.section("Customise");
        if(active){
            for(String page:new String[]{"Favourites","Hidden apps","Apps","App timers","Visibility","Wallpaper"})
                h.link(page,()->h.go(page));
        }else h.hint("Activate this profile to edit its apps, visibility and limits.");
        h.link("Rename",()->h.input("Profile name",store.name(id),false,s->{
            if(!valid(s,id))return false;
            p.edit().putString("profile."+id,s).apply();h.redraw();return true;
        }));
        h.link("Duplicate",()->create(id));
        h.hint("Copies include app choices and limits. Their schedule and usage start fresh.");
        if(!active&&!id.equals(ProfileStore.DEFAULT))
            h.link("Delete profile",()->h.confirm("Delete "+store.name(id)+"?",
                "Its layout, schedule and timer limits will be removed.","Delete",()->{
                store.remove(id);h.walls.cleanup();schedule();h.onBackPressed();
            }));
    }
    void edit(String id){
        int start=h.num("from."+id,540),end=h.num("to."+id,1020),days=h.num("days."+id,0);
        h.hint(store.name(id)+" · Select the days this profile starts. An earlier end time means the following morning.");
        for(boolean first:new boolean[]{true,false}){
            int initial=first?start:end;
            h.row(first?"Start":"End",h.wellbeing.clock(initial),()->{
                TimePickerDialog d=new TimePickerDialog(h,h.dialogStyle,(picker,hour,minute)->{
                    int v=hour*60+minute;
                    if(v==(first?end:start)){h.say("Choose different times.");return;}
                    change((first?"from.":"to.")+id,v);
                },initial/60,initial%60,true);
                h.modal=d;d.show();
            });
        }
        h.section("Repeat");
        for(int i=0;i<7;i++){
            int bit=1<<i;
            h.row(DayOfWeek.of(i+1).getDisplayName(java.time.format.TextStyle.FULL,Locale.getDefault()),
                (days&bit)==0?"Off":"On",()->change("days."+id,days^bit));
        }
        if(days!=0)h.link("Clear schedule",()->change("days."+id,0));
        if(!h.on("auto",false))h.hint("Turn on Follow schedules in Profiles to enable automatic switching.");
    }
    void change(String k,int value){
        p.edit().putInt(k,value).remove("manualUntil").apply();
        if(!sync(true))h.redraw();
    }
}
