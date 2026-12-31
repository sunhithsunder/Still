package in.stillhome.launcher;

import android.content.SharedPreferences;
import java.time.*;
import java.util.*;

/** The active profile keeps the v0.3 keys. Only inactive profiles have a slot. */
final class ProfileStore {
    static final String DEFAULT="home";
    static final Set<String> CONFIG=set("remind gap category rank hide exclude name limit session cool weekly launchCap days start end dow0 dow1 dow2 dow3 dow4 dow5 dow6 group groupName");
    static final Set<String> COUNTERS=set("day used extra paused until run week weekUsed opens stamp count granted pass hit");
    static final Set<String> LOCAL=set("wall fav lock mode battery showFav clock date status indicators music allPause");
    static Set<String> set(String names){return new HashSet<>(Arrays.asList(names.split(" ")));}
    final SharedPreferences p;
    ProfileStore(SharedPreferences prefs){p=prefs;}
    static boolean local(String k,boolean counters){
        int i=k.indexOf(':');
        if(i<0)return LOCAL.contains(k) && (counters || !k.equals("allPause"));
        String head=k.substring(0,i);
        return CONFIG.contains(head)||(counters && COUNTERS.contains(head));
    }
    static void put(SharedPreferences.Editor e,String k,Object v){
        if(v instanceof Integer)e.putInt(k,(Integer)v);
        else if(v instanceof Long)e.putLong(k,(Long)v);
        else if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);
        else if(v instanceof String)e.putString(k,(String)v);
        else throw new IllegalArgumentException("Unknown setting type");
    }
    String active(){return p.getString("active",DEFAULT);}
    String name(String id){return p.getString("profile."+id,"Everyday");}
    List<String> ids(){
        List<String> result=new ArrayList<>();
        result.add(DEFAULT);
        for(String id:p.getString("profiles","").split(","))if(!id.isEmpty())result.add(id);
        return result;
    }
    String slot(String id){return "slot."+id+".";}
    String create(String title,String source){
        String id=UUID.randomUUID().toString();
        String other=p.getString("profiles","");
        SharedPreferences.Editor e=p.edit().putString("profiles",other.isEmpty()?id:other+","+id)
            .putString("profile."+id,title);
        e.putString(slot(id)+"fav","");
        if(source!=null){
            String prefix=active().equals(source)?"":slot(source);
            for(Map.Entry<String,?> a:p.getAll().entrySet()){
                if(!a.getKey().startsWith(prefix))continue;
                String key=a.getKey().substring(prefix.length());
                if(local(key,false))put(e,slot(id)+key,a.getValue());
            }
        }
        e.apply();return id;
    }
    void remove(String id){
        if(DEFAULT.equals(id)||active().equals(id))return;
        List<String> all=ids();all.remove(DEFAULT);all.remove(id);
        SharedPreferences.Editor e=p.edit().putString("profiles",String.join(",",all));
        for(String k:p.getAll().keySet())if(k.startsWith(slot(id)) || k.equals("profile."+id) ||
            k.equals("days."+id)||k.equals("from."+id)||k.equals("to."+id))e.remove(k);
        if(id.equals(p.getString("base","")))e.remove("base");
        if(id.equals(p.getString("temp","")))e.remove("temp").remove("expires");
        e.apply();
    }
    void switchTo(String id){
        String old=active();
        if(old.equals(id)||!ids().contains(id))return;
        SharedPreferences.Editor e=p.edit();
        Map<String,?> map=p.getAll();
        String save=slot(old),take=slot(id);
        for(String k:map.keySet()){
            if(k.startsWith(save))e.remove(k);
            else if(local(k,true)){put(e,save+k,map.get(k));e.remove(k);}
        }
        for(String k:map.keySet())if(k.startsWith(take)){
            put(e,k.substring(take.length()),map.get(k));e.remove(k);
        }
        e.putString("active",id).apply();
    }
    static final class Plan {
        long next=Long.MAX_VALUE,start=Long.MIN_VALUE;
        String winner="";
        void include(String id,ZonedDateTime now,int mask,int from,int to){
            if(mask==0||from==to)return;
            long at=now.toInstant().toEpochMilli();
            for(int i=-1;i<=7;i++){
                LocalDate d=now.toLocalDate().plusDays(i);
                if((mask & (1<<(d.getDayOfWeek().getValue()-1)))==0)continue;
                long a=d.atTime(from/60,from%60).atZone(now.getZone()).toInstant().toEpochMilli();
                long b=d.plusDays(to<from?1:0).atTime(to/60,to%60).atZone(now.getZone()).toInstant().toEpochMilli();
                if(a>at){next=Math.min(next,a);break;}
                if(at<b){
                    next=Math.min(next,b);
                    if(a>=start){start=a;winner=id;}
                }
            }
        }
    }
    Plan plan(ZonedDateTime now){
        Plan plan=new Plan();
        if(p.getBoolean("auto",false))for(String id:ids())
            plan.include(id,now,p.getInt("days."+id,0),p.getInt("from."+id,540),p.getInt("to."+id,1020));
        return plan;
    }
    long expires(){return p.getLong("expires",0);}
    long next(ZonedDateTime now){
        long at=now.toInstant().toEpochMilli();
        if(expires()>at)return expires();
        return plan(now).next;
    }
    String target(ZonedDateTime now){
        long time=now.toInstant().toEpochMilli();
        if(expires()>time)return p.getString("temp",DEFAULT);
        String base=p.getString("base",DEFAULT);
        if(time<p.getLong("manualUntil",0))return base;
        String s=plan(now).winner;
        return s.isEmpty()?base:s;
    }
    boolean sync(){
        String goal=target(ZonedDateTime.now());
        if(active().equals(goal))return false;
        switchTo(goal);return true;
    }
    void select(String id,int minutes){
        if(!ids().contains(id))return;
        SharedPreferences.Editor e=p.edit();
        if(minutes>0)e.putString("temp",id).putLong("expires",System.currentTimeMillis()+minutes*60000L);
        else{
            Plan plan=plan(ZonedDateTime.now());
            e.putString("base",id).remove("temp").remove("expires")
             .putLong("manualUntil",plan.winner.isEmpty()?0:plan.next);
        }
        e.apply();switchTo(id);
    }
}