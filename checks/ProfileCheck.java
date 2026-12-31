package in.stillhome.launcher;

import android.content.SharedPreferences;
import java.io.IOException;
import java.time.ZonedDateTime;
import java.util.*;

public class ProfileCheck {
    static int checks;
    static void ok(boolean pass,String test){
        if(!pass)throw new AssertionError(test);
        checks++;
    }
    static void bad(ConfigFile file,String key,Object value)throws Exception{
        Object old=file.options.put(key,value);
        try{file.encode();throw new AssertionError(key);}
        catch(IOException expected){checks++;}
        if(old==null)file.options.remove(key);else file.options.put(key,old);
    }
    static void reject(byte[] bytes)throws Exception{
        try{ConfigFile.decode(bytes);throw new AssertionError("corrupt backup");}
        catch(IOException expected){checks++;}
    }
    public static void main(String[] args)throws Exception{
        SharedPreferences p=new SharedPreferences();
        p.edit().putString("fav","a,b").putInt("limit:a",15).putLong("used:a",3000L)
            .putBoolean("hide:c",true).putInt("theme",2).putString("name:b","Notes")
            .putInt("dow0:a",1).putBoolean("music",true).putBoolean("stats",true).apply();
        ProfileStore s=new ProfileStore(p);
        ok(s.name(s.active()).equals("Everyday"),"upgrade");
        String work=s.create("Work","home"),quiet=s.create("Quiet",null);
        s.select(work,0);
        ok(p.getString("fav","").equals("a,b") && p.getBoolean("hide:c",false),"copied apps");
        ok(p.getInt("limit:a",0)==15 && p.getInt("dow0:a",0)==1,"copied rules");
        ok(!p.contains("used:a"),"fresh budget");
        p.edit().putLong("used:a",4000L).putString("fav","b").putInt("limit:a",5).apply();
        s.select(quiet,0);
        ok(p.getString("fav","missing").isEmpty() && !p.contains("limit:a"),"clean profile");
        ok(!p.contains("hide:c") && !p.contains("music"),"fresh visibility");
        ok(p.getInt("theme",0)==2 && p.getBoolean("stats",false),"global settings");
        s.select("home",0);
        ok(p.getLong("used:a",0)==3000 && p.getString("fav","").equals("a,b"),"preserved v0.3 counters");
        String copy=s.create("Copy",work);
        s.select(copy,0);
        ok(p.getString("fav","").equals("b") && !p.contains("used:a"),"copy inactive");
        s.remove(copy);ok(s.ids().contains(copy),"protect active");
        s.select(work,0);s.remove(copy);
        ok(!s.ids().contains(copy) && !p.contains("profile."+copy),"delete");
        ok(p.getLong("used:a",0)==4000 && p.getInt("limit:a",0)==5,"return to profile");
        s.select("home",0);
        ZonedDateTime mon=ZonedDateTime.parse("2026-12-28T22:00+05:30");
        p.edit().putBoolean("auto",true).putInt("days."+work,1).putInt("from."+work,1320)
            .putInt("to."+work,360).apply();
        ok(s.target(mon.minusMinutes(1)).equals("home"),"before start");
        ok(s.target(mon).equals(work),"start inclusive");
        ok(s.target(mon.plusHours(7)).equals(work),"overnight");
        ok(s.target(mon.plusHours(8)).equals("home"),"end exclusive");
        ok(s.target(mon.plusDays(1)).equals("home"),"weekday");
        ok(s.next(mon)==mon.plusHours(8).toInstant().toEpochMilli(),"next boundary");
        p.edit().putInt("days."+quiet,2).putInt("from."+quiet,0).putInt("to."+quiet,60).apply();
        ok(s.target(mon.plusHours(2)).equals(quiet),"overlap");
        ok(s.target(mon.plusHours(3)).equals(work),"resume");
        p.edit().putLong("manualUntil",mon.plusHours(2).toInstant().toEpochMilli()).apply();
        ok(s.target(mon).equals("home"),"manual override");
        ok(s.target(mon.plusHours(2)).equals(quiet),"manual expires");
        p.edit().putString("temp",work).putLong("expires",mon.plusMinutes(150).toInstant().toEpochMilli()).apply();
        ok(s.target(mon).equals(work) && s.target(mon.plusHours(2)).equals(work),"temporary override");
        ok(s.target(mon.plusMinutes(150)).equals(quiet),"temporary expires");
        p.edit().putBoolean("auto",false).remove("manualUntil").apply();
        s.select(quiet,10);ok(s.active().equals(quiet),"activate temporary");
        p.edit().putLong("expires",1).apply();ok(s.sync() && s.active().equals("home"),"auto return");
        ConfigFile file=new ConfigFile();
        for(Map.Entry<String,?> e:p.getAll().entrySet())if(ConfigFile.keep(e.getKey()))file.options.put(e.getKey(),e.getValue());
        ok(!file.options.containsKey("stats")&&!file.options.containsKey("temp")&&!file.options.containsKey("expires"),"privacy");
        ok(!file.options.containsKey("used:a")&&!file.options.containsKey(s.slot(work)+"used:a"),"omit usage");
        String font=UUID.randomUUID().toString(),group="#"+UUID.randomUUID();
        file.options.put("type."+font,"Example");file.options.put("file0",font);
        file.options.put("group:a",group);file.options.put("groupName:"+group,"Games");
        file.options.put("canvas",0xff151515);file.options.put("opacity2",80);file.options.put("gesture0",8);
        file.options.put("phrase","బాగుంది");file.fonts.put(font,new byte[128]);
        byte[] data=file.encode();ConfigFile read=ConfigFile.decode(data);
        ok(read.options.equals(file.options),"backup round trip");
        ok(Arrays.equals(file.fonts.get(font),read.fonts.get(font)),"font payload");
        reject(Arrays.copyOf(data,data.length-1));data[data.length/2]^=1;reject(data);
        bad(file,"active","missing");bad(file,"theme",9);bad(file,"fav",5);bad(file,"pos",3);
        bad(file,"file0","../x");bad(file,"from."+work,1440);bad(file,"stats",true);
        bad(file,"slot."+work+".auto",true);bad(file,"slot."+work+".used:a",1);
        bad(file,"gesture0",11);bad(file,"opacity2",0);bad(file,"type../bad","path");
        System.out.println(checks+" profile and backup checks passed");
    }
}
