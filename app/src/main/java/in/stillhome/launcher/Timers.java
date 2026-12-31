package in.stillhome.launcher;

import android.content.*;
import android.provider.Settings;
import android.telecom.TelecomManager;
import java.time.ZonedDateTime;
import java.util.*;

final class Timers {
    final SharedPreferences p;
    final Set<String> exempt = new HashSet<>();
    Timers(Context c) {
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
    int limit(String pkg){return exempt.contains(pkg)?0:p.getInt("limit:"+pkg,0);}
    Budget state(String pkg){
        Budget b=new Budget(p.getLong("day:"+pkg,-1),p.getLong("used:"+pkg,0),
            p.getLong("extra:"+pkg,0),p.getBoolean("paused:"+pkg,false));
        b.tick(today(),0,false);
        return b;
    }
    void save(String pkg,Budget b){
        p.edit().putLong("day:"+pkg,b.day).putLong("used:"+pkg,b.used)
            .putLong("extra:"+pkg,b.extra).putBoolean("paused:"+pkg,b.paused).apply();
    }
    void set(String pkg,int min){
        if(exempt.contains(pkg)) return;
        Budget b=state(pkg);
        b.extra=0; b.paused=false;
        save(pkg,b);
        p.edit().putInt("limit:"+pkg,min).apply();
    }
    void remove(String pkg){
        SharedPreferences.Editor e=p.edit();
        for(String k:new String[]{"limit:","day:","used:","extra:","paused:"})e.remove(k+pkg);
        e.apply();
    }
    boolean blocked(String pkg){
        int min=limit(pkg);
        return min>0 && state(pkg).remaining(min)==0;
    }
}