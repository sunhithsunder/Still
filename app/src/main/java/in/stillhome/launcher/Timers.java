package in.stillhome.launcher;

import android.content.*;
import android.provider.Settings;
import android.telecom.TelecomManager;
import java.time.ZonedDateTime;
import java.util.*;

final class Timers {
    final SharedPreferences p;
    final Set<String> exempt = new HashSet<>();
    final Journal journal;
    Timers(Context c) {
        journal=new Journal(c);
        p = c.getSharedPreferences("still", Context.MODE_PRIVATE);
        Collections.addAll(exempt, "android","com.android.systemui","com.android.settings",
            "com.android.phone","com.android.server.telecom","com.android.dialer",
            "com.google.android.dialer","com.android.emergency", c.getPackageName());
        TelecomManager tm=c.getSystemService(TelecomManager.class);
        if (tm!=null) exempt.add(tm.getDefaultDialerPackage());
        for (Intent i : new Intent[]{new Intent(Settings.ACTION_SETTINGS),new Intent(Intent.ACTION_DIAL),
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)}) {
            ComponentName n=i.resolveActivity(c.getPackageManager());
            if(n!=null) exempt.add(n.getPackageName());
        }
    }
    long today(){return Budget.day(ZonedDateTime.now(),p.getInt("reset",0));}
    int n(String key){return p.getInt(key,0);}
    long l(String key){return p.getLong(key,0);}
    int limit(String pkg){return exempt.contains(pkg)?0:n("limit:"+pkg);}
    boolean personal(String id){return p.contains("limit:"+id);}
    String group(String pkg){return p.getString("group:"+pkg,"");}
    boolean timed(String pkg){return !exempt.contains(pkg) && (personal(pkg)||p.contains("group:"+pkg));}
    int daily(String pkg,long day){
        return p.getInt("dow"+Policy.weekday(day)+":"+pkg,limit(pkg));
    }
    boolean todayOnly(String pkg,long day){return l("stamp:"+pkg)==day;}
    int count(String pkg){return todayOnly(pkg,today())?n("count:"+pkg):0;}
    int granted(String pkg){return todayOnly(pkg,today())?n("granted:"+pkg):0;}
    long weeklyUsage(String pkg,long day){
        return l("week:"+pkg)==Policy.monday(day)?l("weekUsed:"+pkg):0;
    }
    boolean allPaused(){return p.getLong("allPause",-1)==today();}
    Budget state(String pkg){return state(pkg,today());}
    Budget state(String pkg,long day){
        Budget b=new Budget(p.getLong("day:"+pkg,-1),l("used:"+pkg),
            l("extra:"+pkg),p.getBoolean("paused:"+pkg,false));
        b.tick(day,0,false);
        return b;
    }
    void write(SharedPreferences.Editor e,String pkg,Budget b){
        e.putLong("day:"+pkg,b.day).putLong("used:"+pkg,b.used)
            .putLong("extra:"+pkg,b.extra).putBoolean("paused:"+pkg,b.paused);
    }
    void save(String pkg,Budget b){
        SharedPreferences.Editor e=p.edit();write(e,pkg,b);e.apply();
    }
    void set(String pkg,int min){
        if(exempt.contains(pkg))return;
        Budget b=state(pkg);
        b.extra=0;b.paused=false;
        SharedPreferences.Editor e=p.edit();write(e,pkg,b);
        e.putInt("limit:"+pkg,min).remove("pass:"+pkg).apply();
    }
    void option(String pkg,String key,int value){
        if(exempt.contains(pkg))return;
        SharedPreferences.Editor e=p.edit().putInt("limit:"+pkg,limit(pkg));
        if(value<0)e.remove(key+":"+pkg);else e.putInt(key+":"+pkg,value);
        if(key.equals("session")||key.equals("cool"))e.remove("until:"+pkg).remove("run:"+pkg);
        e.apply();
    }
    private static final String[] fields={"limit","day","used","extra","paused","session","cool","until","run",
        "weekly","week","weekUsed","launchCap","opens","days","start","end","stamp","count","granted","pass",
        "dow0","dow1","dow2","dow3","dow4","dow5","dow6","hit","groupName"};
    void remove(String pkg){
        SharedPreferences.Editor e=p.edit();
        for(String k:fields)e.remove(k+":"+pkg);
        if(pkg.startsWith("#"))for(String k:p.getAll().keySet()){
            if(k.startsWith("group:") && pkg.equals(p.getString(k,"")))detach(e,k.substring(6));
        }
        e.apply();
    }
    void detach(SharedPreferences.Editor e,String pkg){
        e.remove("group:"+pkg);
        if(!personal(pkg))for(String k:fields)e.remove(k+":"+pkg);
    }
    void clearAll(){
        SharedPreferences.Editor e=p.edit().remove("allPause");
        Set<String> keys=new HashSet<>(Arrays.asList(fields));keys.add("group");
        for(String k:p.getAll().keySet()){
            int colon=k.indexOf(':');
            if(colon>0 && keys.contains(k.substring(0,colon)))e.remove(k);
        }
        e.apply();
    }
    Policy policy(String pkg,ZonedDateTime now){
        Policy a=new Policy();
        long day=Budget.day(now,n("reset"));
        Budget b=state(pkg,day);
        a.paused=b.paused || p.getLong("allPause",-1)==day;
        a.daily=daily(pkg,day);a.used=b.used;a.extra=b.extra;
        a.weekly=n("weekly:"+pkg);a.weekUsed=weeklyUsage(pkg,day);
        a.launchCap=n("launchCap:"+pkg);
        a.session=n("session:"+pkg);
        if(todayOnly(pkg,day)){
            a.launches=n("opens:"+pkg);a.pass=l("pass:"+pkg);
            a.sessionUsed=l("run:"+pkg);
        }
        a.cooldown=Math.max(0,l("until:"+pkg)-now.toInstant().toEpochMilli());
        String g=group(pkg);
        if(!g.isEmpty()){
            Budget shared=state(g,day);
            a.group=shared.paused?0:limit(g);a.groupUsed=shared.used;
        }
        a.scheduled=Policy.schedule(now,n("days:"+pkg),n("start:"+pkg),n("end:"+pkg));
        return a;
    }
    Policy.Gate gate(String pkg){
        return timed(pkg)?policy(pkg,ZonedDateTime.now()).evaluate(false):new Policy.Gate();
    }
    boolean blocked(String pkg){return gate(pkg).blocked();}
    private SharedPreferences.Editor counters(String pkg,long day){
        SharedPreferences.Editor e=p.edit();
        if(!todayOnly(pkg,day))e.putLong("stamp:"+pkg,day).putInt("count:"+pkg,0)
            .putInt("opens:"+pkg,0).putInt("granted:"+pkg,0).putLong("pass:"+pkg,0).putLong("run:"+pkg,0);
        return e;
    }
    void enter(String pkg){
        if(!timed(pkg))return;
        long day=today();
        int opens=todayOnly(pkg,day)?n("opens:"+pkg):0;
        counters(pkg,day).putInt("opens:"+pkg,opens+1).putLong("run:"+pkg,0).apply();
    }
    void leave(String pkg){
        if(!timed(pkg))return;
        int cool=n("cool:"+pkg);
        SharedPreferences.Editor e=p.edit().remove("run:"+pkg);
        if(cool>0)e.putLong("until:"+pkg,System.currentTimeMillis()+cool*Policy.MIN);
        e.apply();
    }
    void hit(String pkg){
        long day=today();
        if(p.getBoolean("history",false)&&l("hit:"+pkg)!=day){
            p.edit().putLong("hit:"+pkg,day).apply();
            journal.add(Journal.HIT,day,pkg,1);
        }
    }
    boolean allow(String pkg,int minutes){
        return Policy.allowed(count(pkg),granted(pkg),minutes,n("maxCount"),n("maxMinutes"),p.getBoolean("allDay",true));
    }
    boolean grant(String pkg,int minutes){
        if(!allow(pkg,minutes)||!timed(pkg))return false;
        return extend(pkg,minutes);
    }
    void emergency(String pkg){if(timed(pkg))extend(pkg,5);}
    private boolean extend(String pkg,int minutes){
        long day=today();
        SharedPreferences.Editor e=counters(pkg,day);
        if(minutes==0){Budget b=state(pkg,day);b.paused=true;write(e,pkg,b);}
        e.putLong("pass:"+pkg,minutes*Policy.MIN).putInt("count:"+pkg,count(pkg)+1)
            .putInt("granted:"+pkg,granted(pkg)+minutes).apply();
        if(p.getBoolean("history",false)){
            journal.add(Journal.COUNT,day,pkg,1);
            journal.add(Journal.GRANTED,day,pkg,minutes);
        }
        return true;
    }
    void charge(String pkg,long ms,long day){
        if(ms<=0 || exempt.contains(pkg))return;
        if(p.getBoolean("stats",false))journal.add(Journal.SCREEN,day,pkg,ms);
        if(!timed(pkg))return;
        boolean same=todayOnly(pkg,day);
        long pass=same?l("pass:"+pkg):0;
        long session=same?l("run:"+pkg):0;
        Budget b=state(pkg,day);
        b.tick(day,ms,true);
        SharedPreferences.Editor e=counters(pkg,day);
        write(e,pkg,b);
        e.putLong("run:"+pkg,session+ms).putLong("pass:"+pkg,Math.max(0,pass-ms))
            .putLong("week:"+pkg,Policy.monday(day)).putLong("weekUsed:"+pkg,weeklyUsage(pkg,day)+ms);
        String g=group(pkg);
        if(!g.isEmpty()){
            Budget shared=state(g,day);shared.tick(day,ms,true);write(e,g,shared);
        }
        e.apply();
        if(p.getBoolean("history",false)){
            journal.add(Journal.USED,day,pkg,ms);
            journal.add(Journal.EXTRA,day,pkg,Math.min(ms,pass));
        }
    }
}