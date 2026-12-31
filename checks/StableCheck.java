package in.stillhome.launcher;

import java.util.*;
import android.content.SharedPreferences;
import static in.stillhome.launcher.Scene.*;

public class StableCheck {
    static int passed;
    static void ok(boolean condition,String label){
        if(!condition)throw new AssertionError(label);
        passed++;
    }
    static void malformed(Scene s){
        try{Scene.parse(s.encode());throw new AssertionError("Expected rejection");}
        catch(IllegalArgumentException expected){passed++;}
    }
    public static void main(String[] args)throws Exception{
        ok(!Scene.darkIcons(Scene.lum(0xff000000),false,true),"white icons on black");
        ok(Scene.darkIcons(Scene.lum(0xffffffff),false,false),"dark icons on white");
        ok(Scene.darkIcons(.18f,true,true),"parallax holds dark icons");
        ok(!Scene.darkIcons(.18f,true,false),"parallax holds light icons");
        ok(Scene.darkIcons(.22f,true,false),"changes to a bright background");
        ok(!Scene.darkIcons(.11f,true,true),"changes to a dark background");
        Scene s=new Scene();
        for(int i=0;i<=8;i++){
            s.v[SOURCE]=i;s.photo=i==PHOTO?UUID.randomUUID().toString():"";
            ok(Scene.parse(s.encode()).encode().equals(s.encode()),"source "+i);
            ok(Scene.portable(s.encode())==(i!=PHOTO),"photo excluded");
        }
        ok(s.scale(PORTRAIT,100,200,400,400)==.5f,"fill");
        s.v[PORTRAIT]=1;ok(s.scale(PORTRAIT,100,200,400,400)==.25f,"fit");
        s.v[LANDSCAPE]=2;s.v[LANDSCAPE+1]=200;
        ok(s.scale(LANDSCAPE,200,100,400,400)==2f,"centre with zoom");
        s.outline.addAll(Arrays.asList(0,0,400,0,10000,10000));
        ok(Scene.parse(s.encode()).outline.equals(s.outline),"mask");
        s.outline.add(5);malformed(s);s.outline.clear();
        s.v[GRAY]=101;malformed(s);s.v[GRAY]=0;s.v[SOURCE]=PHOTO;s.photo="../file";malformed(s);
        ok(Scene.ink(0xff000000)==0xffffffff && Scene.ink(0xffffffff)==0xff000000,"adaptive text");
        ok(Math.abs(Scene.ratio(0xffffffff,0xff000000)-21)<.001,"contrast");
        for(int i=0;i<256;i++){
            int rgb=0xff000000+i*0x010101;
            if(Scene.ratio(Scene.ink(rgb),rgb)<4.5)throw new AssertionError("contrast "+i);
        }
        passed++;
        int[] patch=new int[35];Arrays.fill(patch,0xff6699cc);
        Softener.apply(patch,7,5,3);
        ok(Arrays.stream(patch).allMatch(v->v==0xff6699cc),"constant image");
        Arrays.fill(patch,0xff000000);patch[17]=0xffffffff;
        Softener.apply(patch,7,5,1);
        ok(patch[16]==patch[18]&&patch[10]==patch[24]&&patch[16]!=0xff000000,"symmetric blur");
        int[] column={0xffff0000,0xff0000ff};
        Softener.apply(column,1,2,4);
        ok((column[0]&255)>0 && ((column[1]>>16)&255)>0,"narrow image");
        SharedPreferences p=new SharedPreferences();ProfileStore store=new ProfileStore(p);
        Scene a=new Scene();a.v[SOURCE]=6;
        p.edit().putString("wall",a.encode()).putInt("rank:com.app",3).putString("remind:com.app","Stop")
            .putString("category:com.app","Study").putInt("gap:com.app",7).apply();
        String copy=store.create("work","home");store.select(copy,0);
        ok(p.getString("wall","").equals(a.encode()),"copied wallpaper");
        a.v[SOURCE]=7;p.edit().putString("wall",a.encode()).apply();store.select("home",0);
        ok(Scene.parse(p.getString("wall","")).source()==6,"separate scenes");
        ProfileStore restart=new ProfileStore(p);restart.select(copy,0);
        ok(Scene.parse(p.getString("wall","")).source()==7,"reload scene");
        ConfigFile file=new ConfigFile();
        for(Map.Entry<String,?> e:p.getAll().entrySet())if(ConfigFile.keep(e.getKey()))file.options.put(e.getKey(),e.getValue());
        for(String name:new String[]{"only","strict","hc","themeAuto","emergency","single","jump"})file.options.put(name,true);
        file.options.put("gesture5",10);file.options.put("offsetY1",-100);file.options.put("weight1",6);
        file.options.put("dawn",350);file.options.put("deleteDelay",2);file.options.put("strength",1);
        ok(!ConfigFile.keep("secureHidden")&&!ConfigFile.keep("secureSettings"),"lock consent");
        byte[] raw=file.encode();
        ok(!Vault.locked(raw)&&ConfigFile.decode(raw).options.equals(file.options),"plaintext compatibility");
        byte[] sealed=Vault.seal(raw,"test password only".toCharArray());
        ok(Vault.locked(sealed),"password envelope");
        ok(Arrays.equals(raw,Vault.open(sealed,"test password only".toCharArray())),"restore");
        try{Vault.open(sealed,"wrong password".toCharArray());throw new AssertionError("Wrong password accepted");}
        catch(java.security.GeneralSecurityException expected){passed++;}
        System.out.println(passed+" wallpaper, profile and backup checks passed");
    }
}
