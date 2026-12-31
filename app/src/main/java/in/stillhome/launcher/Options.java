package in.stillhome.launcher;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.time.*;

final class Options {
    final Home h;
    final SharedPreferences p;
    final SharedPreferences presets;
    Runnable autoOpen;
    String lastSection="";
    Options(Home home){h=home;p=h.p;presets=h.getSharedPreferences("looks",0);}
    void drawer(){
        h.choice("Order","order",new String[]{"Alphabetical","Custom","Categories"},0);
        h.link("Arrange apps",()->h.go("App order"));
        h.hint("Give each app a category or a custom position. Unassigned apps stay alphabetical.");
        h.toggle("Alphabet jump","jump",false);
        h.toggle("Search only","only",false);
        h.toggle("Open a single result","single",false);
        h.hint("Search only always shows the search box. A single match opens after you stop typing for 700 milliseconds.");
        h.link("Search and headings",()->h.go("Visibility"));
    }
    void order(){
        for(Home.Entry a:ordered(new ArrayList<>(h.apps))){
            if(h.on("hide:"+a.pkg,false))continue;
            h.row(a.name,h.num("order",0)==2?category(a):String.valueOf(h.num("rank:"+a.pkg,0)),()->edit(a));
        }
    }
    void edit(Home.Entry a){
        h.menu(a.name,new String[]{"Set position","Set category","Clear both"},-1,i->{
            if(i==0)h.wellbeing.number("Position · 1 comes first",Math.max(1,h.num("rank:"+a.pkg,1)),1,9999,n->{
                h.put("rank:"+a.pkg,n);h.put("order",1);h.redraw();
            });
            if(i==1)h.input("Category · clear to remove",p.getString("category:"+a.pkg,""),false,value->{
                p.edit().putString("category:"+a.pkg,value.isEmpty()?null:value).putInt("order",2).apply();h.redraw();return true;
            });
            if(i==2){p.edit().remove("rank:"+a.pkg).remove("category:"+a.pkg).apply();h.redraw();}
        });
    }
    String category(Home.Entry a){return p.getString("category:"+a.pkg,"Other");}
    List<Home.Entry> ordered(List<Home.Entry> a){
        int order=h.num("order",0);
        if(order==1)a.sort(Comparator.comparingInt(e->h.num("rank:"+e.pkg,10000)));
        if(order==2)a.sort((x,y)->category(x).compareToIgnoreCase(category(y)));
        return a;
    }
    void jump(){
        TreeMap<String,Integer> start=new TreeMap<>();
        for(int i=0;i<h.adapter.rows.size();i++){
            Object row=h.adapter.rows.get(i);
            if(!(row instanceof Home.Entry))continue;
            String name=((Home.Entry)row).name;
            if(!name.isEmpty())start.putIfAbsent(name.substring(0,name.offsetByCodePoints(0,1)).toUpperCase(Locale.getDefault()),i);
        }
        if(start.isEmpty()){h.say("No apps to jump to");return;}
        String[] names=start.keySet().toArray(new String[0]);
        h.menu("Jump to",names,-1,index->{if(h.list!=null)h.list.setSelection(start.get(names[index]));});
    }
    void stopOpen(){if(autoOpen!=null)h.handler.removeCallbacks(autoOpen);autoOpen=null;}
    void single(List<Home.Entry> result,String key,boolean restore){
        stopOpen();
        if(restore||key.isEmpty()||result.size()!=1||!h.on("single",false))return;
        Home.Entry a=result.get(0);
        autoOpen=()->{
            if(h.active&&h.hasWindowFocus()&&h.is("All apps")&&h.adapter!=null&&h.adapter.first==a
                 &&key.equals(LauncherRules.key(h.query)))h.open(a);
        };
        h.handler.postDelayed(autoOpen,700);
    }
    int sensitivity(float dx,float dy,boolean drawer){
        int n=Math.abs(dy)>=Math.abs(dx)?(dy>0?1:0):(dx<0?2:3);
        return h.num("swipe"+n,h.num("sensitivity",1));
    }
    void gestures(){
        h.choice("Haptic strength","strength",new String[]{"Light","Medium","Strong"},0);
        h.section("Individual sensitivity");
        for(int i=0;i<4;i++)h.choice(Home.gestures[i],"swipe"+i,new String[]{"Low","Normal","High"},h.num("sensitivity",1));
        h.hint("Lock and notifications use Still’s optional Android accessibility service. Lock requires Android 9 or later. Holding empty space in Blank mode always opens Settings.");
    }
    int theme(){
        int base=h.num("theme",0);
        if(!h.on("themeAuto",false))return base;
        int m=LocalTime.now().toSecondOfDay()/60;
        return daylight(m,h.num("dawn",420),h.num("dusk",1140))?3:0;
    }
    static boolean daylight(int now,int from,int to){
        return from<to?now>=from&&now<to:now>=from||now<to;
    }
    void time(String title,String key,int d){
        int now=h.num(key,d);
        h.row(title,h.wellbeing.clock(now),()->{
            TimePickerDialog picker=new TimePickerDialog(h,h.dialogStyle,(view,hour,minute)->{
                int value=hour*60+minute;
                if(value==(key.equals("dawn")?h.num("dusk",1140):h.num("dawn",420))){h.say("Choose different times");return;}
                h.put(key,value);h.redraw();
            },now/60,now%60,true);
            h.modal=picker;picker.show();
        });
    }
    static boolean style(String k){
        return k.matches("theme|themeAuto|dawn|dusk|font[0-3]?|bold[0-3]?|align[0-3]?|size|margin|space|clockSize|dateSize|batterySize|letters[0-3]?|canvas|clockStyle|pos[0-3]?|fade|opacity[0-3]|colour[0-3]|file[0-3]|weight[0-3]|offset[XY][0-3]|24|format|gap:.*");
    }
    void styles(){
        h.toggle("Schedule light and dark","themeAuto",false);
        if(h.on("themeAuto",false)){
            time("Light from","dawn",420);time("Dark from","dusk",1140);
            h.hint("Applies to the base theme. Your wallpaper and custom colours take priority.");
        }
        h.section("Appearance presets");
        h.hint("Save type, positions, colours, spacing and theme settings on this phone. Wallpaper belongs to the profile.");
        h.link("Save current appearance",()->h.input("New preset","",false,name->{
            if(name.isEmpty()||presets.contains("look."+name))return false;
            String id=UUID.randomUUID().toString();
            SharedPreferences.Editor editor=presets.edit().putString("look."+name,id);
            for(Map.Entry<String,?> entry:p.getAll().entrySet())if(style(entry.getKey()))
                ProfileStore.put(editor,id+entry.getKey(),entry.getValue());
            editor.apply();h.redraw();return true;
        }));
        for(String key:new TreeSet<>(presets.getAll().keySet()))if(key.startsWith("look.")){
            String title=key.substring(5),id=presets.getString(key,"");
            h.link(title,()->h.menu(title,new String[]{"Apply","Delete"},-1,action->{
                SharedPreferences.Editor editor=action==0?p.edit():presets.edit().remove(key);
                if(action==0)for(String old:p.getAll().keySet())if(style(old))editor.remove(old);
                for(Map.Entry<String,?> e:presets.getAll().entrySet())if(e.getKey().startsWith(id)){
                    String k=e.getKey().substring(id.length());
                    if(action==1)editor.remove(e.getKey());
                    else if(!k.startsWith("file")||p.contains("type."+e.getValue()))ProfileStore.put(editor,k,e.getValue());
                }
                editor.apply();h.redraw();
            }));
        }
    }
    void placement(View v,int i){
        int dx=h.dp(h.num("offsetX"+i,0)),dy=h.dp(h.num("offsetY"+i,0));
        v.setTranslationX(dx);v.setTranslationY(dy);
        if(dx!=0||dy!=0)v.addOnLayoutChangeListener((view,l,t,r,b,ol,ot,or,ob)->{
            if(!(view.getParent() instanceof View))return;
            View parent=(View)view.getParent();
            view.setTranslationX(Scene.clamp(dx,-l,parent.getWidth()-r));
            view.setTranslationY(Scene.clamp(dy,-t,parent.getHeight()-b));
        });
    }
    void access(){
        h.toggle("High contrast","hc",false);
        h.choice("Handedness","hand",new String[]{"Default","Left","Right"},0);
        h.hint("Handedness aligns names, settings labels and Home to the chosen side. Explicit element alignments take priority.");
        h.link("Text sizes",()->h.go("Appearance"));
        h.link("Android accessibility",()->h.external(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        h.hint("With TalkBack, use the Home actions menu to open Settings and All apps without relying on swipe gestures.");
    }
    void permissions(){
        h.row("Home app",h.isDefault()?"Still":"Choose",h::makeDefault);h.service();
        h.row("Music access",h.music.granted()?"Granted":"Off",()->h.go("Visibility"));
        h.row("Timer notifications",h.getSystemService(NotificationManager.class).areNotificationsEnabled()?"Allowed":"Off",
            ()->h.external(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,h.getPackageName())));
        h.link("Privacy and locks",()->h.go("Privacy"));
        h.hint("Still has no internet permission. Only files you choose are imported. Android controls access to app timers and playback.");
    }
    void diagnostics(){
        h.hint("Still "+BuildConfig.VERSION_NAME+" · Android "+Build.VERSION.RELEASE+" · "+h.apps.size()+" apps indexed");
        h.hint("Current profile · "+h.profiles.store.name(h.profiles.store.active()));
        h.hint(TimerService.running?"Timer service connected. Check the active profile and pause settings if a limit looks wrong.":"Live timers are off. Check Accessibility after restarting your phone.");
        h.hint("Missing app? Check Hidden apps and drawer search exclusions, then refresh the list.");
        h.hint("Music controls require an active media session and separate notification access.");
        h.link("Refresh installed apps",()->{h.loadApps();h.say("Refreshing apps");});
        h.link("Permissions",()->h.go("Permissions"));
        h.link("Walkthrough",()->h.go("Walkthrough"));
        h.link("Reset a section",()->h.go("Reset sections"));
    }
    void reset(){
        String[] names={"Appearance","Gestures","App drawer","Accessibility","Visibility","Wallpaper"};
        String[] keys={"","gesture[0-5]|swipe[0-3]|target[0-5]|strength|feedback|sensitivity",
            "search|keyboard|headers|scroll|shortcut|order|only|jump|single|category:.*|rank:.*","hc|hand",
            "clock|date|showFav|indicators|music|battery|status|mode","wall"};
        for(int i=0;i<names.length;i++){
            final int k=i;String title=names[i];
            h.link(title,()->h.confirm("Reset "+title+"?","Restore defaults for this section. Timer rules stay unchanged.","Reset",()->{
                SharedPreferences.Editor e=p.edit();
                for(String key:p.getAll().keySet())if(k==0?style(key):key.matches(keys[k]))e.remove(key);
                e.apply();if(k==5)h.walls.cleanup();h.redraw();
            }));
        }
    }
    void tour(){
        h.section("1   Make Home yours");
        h.hint("Hold an app name to manage it. Tap only the name to open it. Swipe up to browse. Hold empty space for Settings.");
        h.link("Choose favourites",()->h.go("Favourites"));
        h.link("Style your home",()->h.go("Live preview"));
        h.link("Choose wallpaper",()->h.go("Wallpaper"));
        h.section("2   Set boundaries");
        h.hint("Create a study profile or set limits on selected apps. Timers need optional Accessibility access for live reminders.");
        h.link("Profiles",()->h.go("Profiles"));
        h.link("App timers",()->h.go("App timers"));
        h.section("3   Finish");
        h.hint("You can change your default home app anytime in Android Settings.");
        h.link("Use Still as home",()->{h.welcomeDone();h.makeDefault();});
        h.link("Done",h::welcomeDone);
    }
    void search(){
        String[] pages={"Appearance|theme size font margins text animations","Live preview|alignment positions weight opacity colour clock",
            "Wallpaper|photo gradient blur depth grayscale grain parallax filters","Styles|light dark schedule presets",
            "Home screen|mode blank lock date time","Visibility|battery music status","Gestures|swipe double tap notifications haptic long press lock",
            "App drawer|categories order alphabet keyboard search","Accessibility|contrast left right hand TalkBack",
            "Profiles|automation schedule temporary focus","Favourites|order spacing","Apps|rename reminders",
            "Hidden apps|unhide","App timers|limits weekly schedule","Shared timers|groups",
            "Ignore settings|phrase delay extensions","Strict focus|cooldown emergency hold ignore delete",
            "Privacy|biometrics hidden lock","Backup and restore|export password encryption","Screen time|tracking usage",
            "Digital wellbeing|history","Permissions|default access","Diagnostics|troubleshooting help","Reset sections|defaults","Walkthrough|guide","Advanced|about reset"};
        EditText input=new EditText(h);input.setHint("Search settings");input.setContentDescription("Search settings");
        input.setSingleLine();input.setTextColor(h.fg);input.setHintTextColor(h.dim);h.add(input);
        List<View> rows=new ArrayList<>();
        for(String item:pages){
            String[] split=item.split("[|]");
            h.row(split[0],split[1],()->h.go(split[0]));rows.add(h.box.getChildAt(h.box.getChildCount()-1));
        }
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable e){
                String q=LauncherRules.key(e.toString());
                for(int i=0;i<pages.length;i++)rows.get(i).setVisibility(LauncherRules.key(pages[i]).contains(q)?View.VISIBLE:View.GONE);
            }
        });
    }
}
