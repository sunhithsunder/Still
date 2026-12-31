package in.stillhome.launcher;

import android.content.*;
import java.util.*;

/** Optional daily aggregates, kept separate from live enforcement counters. */
final class Journal {
    final SharedPreferences data;
    Journal(Context c){data=c.getSharedPreferences("still-journal",Context.MODE_PRIVATE);}
    static final String SCREEN="screen", USED="usage", COUNT="count", EXTRA="extra", GRANTED="granted", UNLOCK="unlock", HIT="hit";
    void add(String field,long day,String id,long amount){
        if(amount<=0)return;
        String key=field+":"+day+":"+id;
        SharedPreferences.Editor edit=data.edit();
        if(data.getLong("trim",Long.MIN_VALUE)!=day){
            for(String k:data.getAll().keySet()){
                String[] parts=k.split(":",3);
                if(parts.length==3 && Long.parseLong(parts[1])<day-30)edit.remove(k);
            }
            edit.putLong("trim",day);
        }
        edit.putLong(key,data.getLong(key,0)+amount).apply();
    }
    static boolean screenKey(String key){
        return key.startsWith(SCREEN+":")||key.startsWith(UNLOCK+":");
    }
    void clear(boolean screen){
        SharedPreferences.Editor e=data.edit();
        for(String k:data.getAll().keySet())if(k.contains(":") && screenKey(k)==screen)e.remove(k);
        e.apply();
    }
    static class Totals {
        long screen,usage,count,extra,granted,hits,unlocks;
        void add(String k,long v){
            switch(k){
                case SCREEN:screen+=v;break;
                case USED:usage+=v;break;
                case COUNT:count+=v;break;
                case EXTRA:extra+=v;break;
                case GRANTED:granted+=v;break;
                case HIT:hits+=v;break;
                case UNLOCK:unlocks+=v;break;
            }
        }
    }
    Map<String,Totals> read(long start,long end){
        Map<String,Totals> result=new HashMap<>();
        for(Map.Entry<String,?> e:data.getAll().entrySet()){
            String[] s=e.getKey().split(":",3);
            if(s.length!=3)continue;
            long day=Long.parseLong(s[1]);
            if(day<start || day>end)continue;
            result.computeIfAbsent(s[2],k->new Totals()).add(s[0],(Long)e.getValue());
        }
        return result;
    }
}