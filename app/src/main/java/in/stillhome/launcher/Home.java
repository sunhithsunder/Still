package in.stillhome.launcher;

import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.*;
import android.text.*;
import android.util.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.text.Collator;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Home extends Activity {
    static final int W=-1,H=-2;
    static final String[] themes={"Black","Charcoal","Paper","White"};
    static final String[] fonts={"Sans","Serif","Mono","Light"};
    static final String[] aligns={"Left","Centre","Right"};
    static final String[] positions={"Top","Centre","Bottom"};
    static final String[] swipes={"Off","All apps","Settings","Camera","Clock","Calendar","App timers","Choose app","Switch profile","Lock screen","Notifications"};
    static final String[] days={"EEEE, d MMMM","EEE, d MMM","d MMMM yyyy","dd / MM / yyyy"};
    static final String[] modes={"Essential","Blank","Custom"};
    static final String[] gestures={"Swipe up","Swipe down","Swipe left","Swipe right","Double tap","Hold empty space"};
    static final int[] defaults={1,2,3,0,0,2};
    static class Entry {
        String pkg,raw,name,originalKey,nameKey;
        ComponentName id;
        Entry(ResolveInfo r,PackageManager pm){
            pkg=r.activityInfo.packageName;
            id=new ComponentName(pkg,r.activityInfo.name);
            raw=r.loadLabel(pm).toString().trim();
            if(raw.isEmpty())raw=pkg;
            originalKey=LauncherRules.key(raw);
        }
        void alias(SharedPreferences p){
            name=p.getString("name:"+pkg,raw);
            nameKey=raw.equals(name)?originalKey:LauncherRules.key(name);
        }
    }
    static class Route {
        String name,arg;
        int scroll,offset;
        Route(String n,String a){name=n;arg=a;}
    }
    final ArrayList<Entry> apps=new ArrayList<>();
    final ArrayList<String> fav=new ArrayList<>();
    final ArrayList<Route> stack=new ArrayList<>();
    SharedPreferences p;
    Timers t;
    Wellbeing wellbeing;
    Profiles profiles;
    Design design;
    Music music;
    Transfer transfer;
    Options extras;
    Walls walls;
    Guard guard;
    int drawnTheme;
    Runnable returned;
    String lastPage="";
    CountDownTimer waiting;
    PackageManager pm;
    int fg,bg,dim,accent,small,align,dialogStyle;
    Typeface face;
    LinearLayout box;
    ScrollView scroll;
    AlertDialog modal;
    EditText search;
    ListView list;
    DrawerAdapter adapter;
    TextView clearSearch,batteryText;
    final HashMap<String,Entry> byPackage=new HashMap<>();
    final ExecutorService loader=Executors.newSingleThreadExecutor();
    boolean active,loaded,dirty=true,loading,blankDown,multi,tracking;
    long shownDay;
    Route touchRoute;
    final BroadcastReceiver packages=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            dirty=true;
            handler.removeCallbacks(reload);
            if(active)handler.postDelayed(reload,250);
        }
    };
    final Runnable reload=this::loadApps;
    String query="";
    float x,y,tapX,tapY;
    boolean startedAtTop,startedAtBottom;
    long start,priorTap;
    final Handler handler=new Handler(Looper.getMainLooper());

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        pm=getPackageManager(); t=new Timers(this); p=t.p;wellbeing=new Wellbeing(this);
        profiles=new Profiles(this);design=new Design(this);music=new Music(this);transfer=new Transfer(this);
        walls=new Walls(this);extras=new Options(this);guard=new Guard(this);
        IntentFilter filter=new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addDataScheme("package");
        if(Build.VERSION.SDK_INT>=33)registerReceiver(packages,filter,RECEIVER_NOT_EXPORTED);
        else registerReceiver(packages,filter);
        stack.add(new Route("Home",""));
        if(!p.getBoolean("welcome",false)) stack.add(new Route("Welcome",""));
        if(state!=null && p.getBoolean("welcome",false)){
            ArrayList<String> history=state.getStringArrayList("history");
            if(history!=null)for(int i=0;i+1<history.size();i+=2)
                stack.add(new Route(history.get(i),history.get(i+1)));
            query=state.getString("query","");
            int[] positions=state.getIntArray("positions");
            if(positions!=null && positions.length==2*stack.size())for(int i=0;i<stack.size();i++){
                stack.get(i).scroll=positions[2*i];stack.get(i).offset=positions[2*i+1];
            }
        }
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);
        ArrayList<String> history=new ArrayList<>();
        for(int i=1;i<stack.size();i++){history.add(stack.get(i).name);history.add(stack.get(i).arg);}
        b.putStringArrayList("history",history);
        rememberScroll();
        int[] positions=new int[stack.size()*2];
        for(int i=0;i<stack.size();i++){
            positions[2*i]=stack.get(i).scroll;positions[2*i+1]=stack.get(i).offset;
        }
        b.putIntArray("positions",positions);b.putString("query",query);
    }
    @Override protected void onNewIntent(Intent i){
        super.onNewIntent(i);setIntent(i);
        if(modal!=null)modal.dismiss();
        if(p.getBoolean("welcome",false)){
            stack.subList(1,stack.size()).clear();
            route().scroll=0;
            if(active && loaded && !resumeBlock())render();
        }
    }
    @Override protected void onResume(){
        super.onResume();active=true;profiles.sync(false);
        if(returned!=null && is("Home"))returned=null;
        if(returned!=null){
            Runnable job=returned;returned=null;
            if(guard.needs(route().name)&&!guard.unlocked){
                Route saved=route();root();
                guard.prompt(()->{go(saved.name,saved.arg);job.run();});
            }else job.run();
        }
        if(!guard.unlocked&&guard.needs(route().name))stack.subList(1,stack.size()).clear();
        if(loaded && !resumeBlock())render();
        if(!loaded && (is("Welcome")||is("Home")))render();
        if(dirty)loadApps();
        handler.postDelayed(pulse,30000);
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==Guard.AUTH){guard.done(result==RESULT_OK);return;}
        if(result==RESULT_OK && (code==Walls.PICK||code>=Transfer.EXPORT&&code<=Transfer.FONT+4))
            returned=()->{if(code==Walls.PICK)walls.result(result,data);else transfer.result(code,result,data);};
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==303){
            boolean enabled=results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED;
            p.edit().putBoolean("notify",enabled).apply();
            if(!enabled)say("Still will use brief on-screen warnings.");
            if(active && is("App timers"))redraw();
        }
    }
    boolean resumeBlock(){
        String pkg=TimerService.pending;
        TimerService.pending=null;
        if(pkg!=null && SystemClock.elapsedRealtime()-TimerService.pendingAt<6000 && t.blocked(pkg)){
            if(modal!=null)modal.dismiss();
            stack.subList(1,stack.size()).clear();
            go("Time",pkg);
            return true;
        }
        return false;
    }
    @Override protected void onPause(){
        rememberScroll();active=false;tracking=false;priorTap=0;
        handler.removeCallbacks(profiles.alarm);music.detach();extras.stopOpen();
        if(walls.stage!=null)walls.stage.stop();
        if(!guard.authenticating){
            guard.unlocked=false;
            if(guard.needs(route().name)&&modal!=null)modal.dismiss();
        }
        handler.removeCallbacks(pulse);handler.removeCallbacks(reload);super.onPause();
    }
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(!active && level>=TRIM_MEMORY_UI_HIDDEN && walls!=null){
            walls.cache=null;walls.cacheKey="";design.cache.clear();
            if(walls.stage!=null)walls.stage.release();
        }
    }
    @Override protected void onDestroy(){
        if(waiting!=null)waiting.cancel();
        if(guard.cancel!=null)guard.cancel.cancel();
        unregisterReceiver(packages);
        loader.shutdownNow();handler.removeCallbacksAndMessages(null);
        if(modal!=null)modal.dismiss();super.onDestroy();
    }
    final Runnable pulse=new Runnable(){
        public void run(){
            if(!active)return;
            profiles.sync(true);
            if(drawnTheme!=extras.theme()&&(is("Home")||is("All apps")))render();
            if(batteryText!=null)updateBattery();
            if(loaded && is("Time") && !t.blocked(route().arg)){root();}
            else if(loaded && shownDay!=t.today()){
                if(is("All apps")){shownDay=t.today();adapter.notifyDataSetChanged();}
                else if(is("Home")||is("Timer")||is("App timers")||is("Shared timer")||is("Shared timers")||is("Screen time")||is("Ignore history"))redraw();
            }
            handler.postDelayed(this,30000);
        }
    };
    void updateBattery(){
        int level=getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        batteryText.setText(level>=0 && level<=100?level+"%":"");
    }
    void loadApps(){
        if(loading || isDestroyed() || !active)return;
        dirty=false;loading=true;
        final String sourceProfile=profiles.store.active();
        loader.execute(()->{
            ArrayList<Entry> next=new ArrayList<>();
            HashSet<String> seen=new HashSet<>();
            try{
                Intent q=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                for(ResolveInfo r:pm.queryIntentActivities(q,0)){
                    if(Thread.currentThread().isInterrupted())return;
                    String id=r.activityInfo.packageName;
                    if(!id.equals(getPackageName()) && seen.add(id))next.add(new Entry(r,pm));
                }
                for(Entry a:next)a.alias(p);
                Collator sort=Collator.getInstance();next.sort((a,b)->sort.compare(a.name,b.name));
            }catch(RuntimeException failure){
                handler.post(()->{
                    if(isDestroyed())return;
                    loading=false;dirty=true;
                    if(!loaded){loaded=true;if(active)render();}
                    if(active)say("Couldn’t load apps. Retry in Settings → Apps.");
                });
                return;
            }
            handler.post(()->{
                if(isDestroyed()||isFinishing())return;
                loading=false;
                apps.clear();apps.addAll(next);
                indexApps(sourceProfile.equals(profiles.store.active()));
                loaded=true;
                if(active && !resumeBlock()){
                    if(is("All apps") && list!=null){rememberScroll();matches(true);}
                    else if(!is("Welcome") || scroll==null)redraw();
                }
                if(dirty && active){handler.removeCallbacks(reload);handler.postDelayed(reload,250);}
            });
        });
    }
    void indexApps(){indexApps(false);}
    void indexApps(boolean sorted){
        fav.clear();byPackage.clear();
        for(Entry a:apps){
            String old=a.name;a.alias(p);if(!a.name.equals(old))sorted=false;
            byPackage.put(a.pkg,a);
        }
        if(!sorted){
            Collator c=Collator.getInstance();
            apps.sort((a,b)->c.compare(a.name,b.name));
        }
        if(!p.contains("fav") && !apps.isEmpty()){
            for(String category:new String[]{Intent.CATEGORY_APP_CONTACTS,Intent.CATEGORY_APP_MESSAGING,
                    Intent.CATEGORY_APP_BROWSER,Intent.CATEGORY_APP_MUSIC,Intent.CATEGORY_APP_CALENDAR}){
                Intent target=Intent.makeMainSelectorActivity(Intent.ACTION_MAIN,category);
                for(ResolveInfo r:pm.queryIntentActivities(target,0)){
                    String id=r.activityInfo.packageName;
                    if(find(id)!=null&&!fav.contains(id)){fav.add(id);break;}
                }
            }
            for(Entry a:apps)if(fav.size()<5 && a.raw.matches("(?i)phone|messages|camera|notes|clock|music|calendar")&&!fav.contains(a.pkg))fav.add(a.pkg);
            saveFav();
        }else for(String pkg:p.getString("fav","").split(","))if(!pkg.isEmpty())fav.add(pkg);
    }
    Entry find(String pkg){return byPackage.get(pkg);}
    String label(String pkg){Entry a=find(pkg);return a==null?pkg:a.name;}
    void saveFav(){p.edit().putString("fav",TextUtils.join(",",fav)).apply();}
    boolean on(String k,boolean def){return p.getBoolean(k,def);}
    int num(String k,int def){return p.getInt(k,def);}
    void put(String k,int v){p.edit().putInt(k,v).apply();}
    void say(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    Route route(){return stack.get(stack.size()-1);}
    boolean is(String name){return name.equals(route().name);}
    void go(String name){go(name,"");}
    void rememberScroll(){
        if(is("All apps") && list!=null && list.getChildCount()>0){
            route().scroll=list.getFirstVisiblePosition();
            route().offset=list.getChildAt(0).getTop()-list.getPaddingTop();
        }else if(scroll!=null)route().scroll=scroll.getScrollY();
    }
    void go(String name,String arg){
        if(guard.route(name,arg))return;
        rememberScroll();
        if(name.equals("All apps"))query="";
        stack.add(new Route(name,arg));render();
    }
    void root(){guard.unlocked=false;stack.subList(1,stack.size()).clear();route().scroll=0;render();}
    @Override public void onBackPressed(){
        if(is("Welcome")){welcomeDone();return;}
        if(is("All apps") && search!=null && !query.isEmpty()){search.setText("");return;}
        if(is("Home")){if(!isDefault())moveTaskToBack(true);return;}
        if(stack.size()>1)stack.remove(stack.size()-1);
        render();
    }
    void welcomeDone(){p.edit().putBoolean("welcome",true).apply();root();}
    void colours(){
        int theme=extras.theme();drawnTheme=theme;
        boolean light=theme>1;
        bg=new int[]{0xff000000,0xff17191a,0xfff3efe5,0xffffffff}[theme];
        if(is("Home") && p.contains("canvas")){bg=design.background();light=Design.light(bg);}
        fg=light?0xff20221f:0xfff2f2ef;
        dim=light?0xff60645f:0xffa1a5a4;
        accent=light?0xff356854:0xffb6d9c7;
        small=light?0xff777973:0xff898d8c;
        if(on("hc",false)){
            fg=dim=accent=small=Scene.ink(bg);
        }
        face=Typeface.create(new String[]{"sans-serif","serif","monospace","sans-serif-light"}[num("font",0)],
            on("bold",false)?Typeface.BOLD:Typeface.NORMAL);
        align=new int[]{Gravity.LEFT,Gravity.CENTER_HORIZONTAL,Gravity.RIGHT}[num("hand",0)==0?num("align",0):num("hand",0)==1?0:2];
        dialogStyle=light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert;
        Window w=getWindow();
        w.setBackgroundDrawable(new ColorDrawable(bg));w.setStatusBarColor(bg);w.setNavigationBarColor(bg);
        w.getDecorView().setSystemUiVisibility(light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
        if((on("secureSettings",false)||on("secureHidden",false)) && !is("Home")&&!is("All apps"))
            w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if(is("Home")&&!on("status",false))w.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        else w.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
    }
    LinearLayout col(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    void add(View v){box.addView(v,new LinearLayout.LayoutParams(W,H));}
    void space(int n){box.addView(new Space(this),new LinearLayout.LayoutParams(W,dp(n)));}
    void flex(){box.addView(new Space(this),new LinearLayout.LayoutParams(W,0,1));}
    void ink(TextView v,String s,int size,int color){
        v.setText(s);v.setTextColor(color);v.setTextSize(size);v.setTypeface(face);
        v.setIncludeFontPadding(false);v.setGravity(Gravity.CENTER_VERTICAL|(num("hand",0)==2?Gravity.RIGHT:Gravity.START));
    }
    TextView text(String s,int size,int color){
        TextView v=new TextView(this);ink(v,s,size,color);add(v);return v;
    }
    void action(View v,Runnable run){
        v.setOnClickListener(q->run.run());v.setFocusable(true);
        v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf((fg&0xffffff)|0x26000000),null,new ColorDrawable(Color.WHITE)));
    }
    void hold(View v,Runnable run){v.setOnLongClickListener(q->{run.run();return true;});}
    void row(String name,String value,Runnable run){
        LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setMinimumHeight(dp(54));
        if(num("hand",0)==2)r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView a=new TextView(this);ink(a,name,18,fg);
        r.addView(a,new LinearLayout.LayoutParams(0,H,1.2f));
        if(value!=null){
            TextView b=new TextView(this);ink(b,value,15,accent);b.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
            r.addView(b,new LinearLayout.LayoutParams(0,H,1));
        }
        action(r,run);add(r);
    }
    void link(String name,Runnable r){row(name,null,r);}
    void hint(String s){TextView v=text(s,15,dim);v.setLineSpacing(dp(4),1);v.setPadding(0,dp(6),0,dp(12));}
    void section(String s){space(22);TextView a=text(s.toUpperCase(Locale.getDefault()),12,dim);a.setLetterSpacing(.12f);space(10);}
    void title(String s){TextView a=text(s,34,fg);a.setLetterSpacing(-.035f);if(Build.VERSION.SDK_INT>=28)a.setAccessibilityHeading(true);space(24);}
    void render(){
        if(isFinishing() || isDestroyed())return;
        if(waiting!=null){waiting.cancel();waiting=null;}
        if(is("Home")||is("All apps"))guard.unlocked=false;
        if(!guard.unlocked && guard.needs(route().name))stack.subList(1,stack.size()).clear();
        music.detach();design.preview=null;extras.stopOpen();
        if(!lastPage.equals(route().name) && on("fade",false) && (is("Home")||is("All apps"))){
            android.view.animation.AlphaAnimation a=new android.view.animation.AlphaAnimation(.65f,1f);
            a.setDuration(150);findViewById(android.R.id.content).startAnimation(a);
        }
        lastPage=route().name;
        tracking=false;priorTap=0;shownDay=t.today();
        batteryText=null;list=null;adapter=null;clearSearch=null;
        if(search!=null){
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(),0);
            search=null;
        }
        colours();walls.setup();
        if(is("All apps")){scroll=null;box=null;drawer();return;}
        scroll=new ScrollView(this);scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);scroll.setVerticalScrollBarEnabled(on("scroll",false));
        box=col();scroll.addView(box,new ScrollView.LayoutParams(W,H));
        int margin=dp(is("Home")?num("margin",30):26);
        box.setPadding(margin,dp(is("Home")?48:18),margin,dp(36));
        if(is("Live preview")||is("Wallpaper")){design.editor();return;}
        if(is("Home")&&walls.enabled())setContentView(new Stage(this,scroll,false));else setContentView(scroll);
        if(is("Home")){
            home();
            if(route().scroll>0){ScrollView s=scroll;int top=route().scroll;s.post(()->s.scrollTo(0,top));}
            return;
        }
        String page=route().name, id=route().arg;
        if(!is("Welcome")&&!is("Time")){
            TextView back=text("Back",16,dim);back.setMinHeight(dp(48));action(back,this::onBackPressed);space(12);
            title(is("App")||is("Timer")?label(id):page);
        }
        switch(page){
            case "Welcome":welcome();break;
            case "Settings":settings();break;
            case "Search settings":extras.search();break;
            case "App drawer":extras.drawer();break;
            case "App order":extras.order();break;
            case "Accessibility":extras.access();break;
            case "Styles":extras.styles();break;
            case "Reset sections":extras.reset();break;
            case "Privacy":guard.privacy();break;
            case "Strict focus":guard.focus();break;
            case "Permissions":extras.permissions();break;
            case "Diagnostics":extras.diagnostics();break;
            case "Walkthrough":extras.tour();break;
            case "Appearance":appearance();break;
            case "Home screen":layout();break;
            case "Visibility":visibility();break;
            case "Gestures":gestures();break;
            case "Favourites":favourites();break;
            case "Apps":case "Hidden apps":case "Add timer":case "Choose app":case "Add favourite":picker(page,id);break;
            case "App":options(id);break;
            case "App timers":case "Timer":case "Time":case "Digital wellbeing":
            case "Shared timers":case "Shared timer":case "Block schedule":case "Daily schedule":
            case "Ignore settings":case "Ignore history":case "Screen time":wellbeing.show(page,id);break;
            case "Profiles":profiles.list();break;
            case "Profile":profiles.detail(id);break;
            case "Profile schedule":profiles.edit(id);break;
            case "Imported fonts":design.manageFonts();break;
            case "Backup and restore":transfer.page();break;
            case "Advanced":advanced();break;
        }
        ScrollView s=scroll;int pos=route().scroll;
        if(pos>0)s.post(()->s.scrollTo(0,pos));
    }

    void welcome(){
        space(54);title("Still");
        hint("A quiet home for your phone.");
        space(26);
        section("Getting around");
        hint("Swipe up for all apps. Hold an app name to add it to your favourites, rename it or set a timer.");
        hint("Hold empty space for Settings, even in Blank mode.");
        hint("Timers are optional. You can try the launcher without granting any access.");
        flex();space(36);
        link("Guided setup",()->go("Walkthrough"));
        link("Choose favourites",()->go("Favourites"));
        link("Use Still as home",()->{welcomeDone();makeDefault();});
        link("Try it first",this::welcomeDone);
    }
    boolean isDefault(){
        ComponentName n=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).resolveActivity(pm);
        return n!=null&&getPackageName().equals(n.getPackageName());
    }
    void makeDefault(){
        if(Build.VERSION.SDK_INT>=29){
            RoleManager m=getSystemService(RoleManager.class);
            if(m!=null && m.isRoleAvailable(RoleManager.ROLE_HOME)&&!m.isRoleHeld(RoleManager.ROLE_HOME)){
                try {startActivityForResult(m.createRequestRoleIntent(RoleManager.ROLE_HOME),25);return;}
                catch(RuntimeException ignored){}
            }
        }
        external(new Intent(Settings.ACTION_HOME_SETTINGS));
    }
    void external(Intent i){
        try{startActivity(i);}catch(RuntimeException e){say("That action isn’t available on this phone.");}
    }
    void open(Entry a){
        if(a==null){say("App unavailable");return;}
        if(t.blocked(a.pkg)){go("Time",a.pkg);return;}
        String message=p.getString("remind:"+a.pkg,"");
        if(!message.isEmpty()){
            confirm(a.name,message,"Open",()->{if(!t.blocked(a.pkg))launch(a);else go("Time",a.pkg);});return;
        }
        launch(a);
    }
    void launch(Entry a){
        if(!is("Home"))root();
        external(Intent.makeMainActivity(a.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }
    void clock(String format,int size,int part,Runnable r){
        TextClock v=new TextClock(this);ink(v,"",size,fg);design.style(v,part);
        v.setFormat12Hour(format);v.setFormat24Hour(format);
        v.setMinHeight(dp(48));v.setMaxLines(format.contains("\n")?2:1);
        if(size>12)v.setAutoSizeTextTypeUniformWithConfiguration(12,size,1,TypedValue.COMPLEX_UNIT_SP);
        if(part==0)v.setTag("time");
        add(v);action(v,r);hold(v,()->go("Settings"));
    }
    void home(){
        box.setClickable(true);
        box.setOnTouchListener((v,e)->{
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN)blankDown=true;
            return false;
        });
        hold(box,()->{
            int action=num("mode",0)==1?2:num("gesture5",2);
            if(action==0||action==2)go("Settings");
            else menu("Home",new String[]{swipes[action],"Settings"},-1,index->{if(index==1)go("Settings");else doGesture(action,5);});
        });
        box.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(v,info);
                info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(0x01020301,"Open Settings"));
                info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(0x01020302,"Open all apps"));
            }
            @Override public boolean performAccessibilityAction(View v,int id,Bundle b){
                if(id==0x01020301||id==0x01020302){go(id==0x01020301?"Settings":"All apps");return true;}
                return super.performAccessibilityAction(v,id,b);
            }
        });
        design.populate();
    }
    void favourite(Entry a){
        boolean blocked=t.blocked(a.pkg);
        String extra="";
        if(on("indicators",false)&&t.timed(a.pkg))extra="   ·   "+remaining(a.pkg);
        int size=num("size",23),color=blocked?small:fg;
        TextView v=new FavouriteLabel(this);
        {
            ink(v,a.name,size,color);
            LinearLayout.LayoutParams content=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            content.gravity=design.gravity(2);content.bottomMargin=dp(num("gap:"+a.pkg,0));
            if(extra.isEmpty()){
                box.addView(v,content);
            }else{
                // Keep the timer visible without making it part of the app button.
                LinearLayout group=new LinearLayout(this){
                    @Override protected void onMeasure(int widthSpec,int heightSpec){
                        // Put the timer on its own line if both labels cannot fit.
                        int natural=MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED);
                        getChildAt(0).measure(natural,heightSpec);
                        getChildAt(1).measure(natural,heightSpec);
                        int needed=getChildAt(0).getMeasuredWidth()+getChildAt(1).getMeasuredWidth();
                        boolean wrap=MeasureSpec.getMode(widthSpec)!=MeasureSpec.UNSPECIFIED
                            && needed>MeasureSpec.getSize(widthSpec);
                        setOrientation(wrap?VERTICAL:HORIZONTAL);
                        super.onMeasure(widthSpec,heightSpec);
                    }
                };
                group.setGravity(design.gravity(2)|Gravity.CENTER_VERTICAL);
                group.setBaselineAligned(false);
                group.addView(v,new LinearLayout.LayoutParams(H,H));
                TextView timer=new TextView(this);
                ink(timer,extra,Math.max(13,size*2/3),dim);
                timer.setLetterSpacing(num("letters",0)/100f);
                group.addView(timer,new LinearLayout.LayoutParams(H,H));
                box.addView(group,content);extras.placement(group,2);
            }
        }
        v.setMinHeight(dp(48));int pad=dp(num("space",12));
        v.setPadding(0,pad,0,pad);design.style(v,2);
        if(extra.isEmpty())extras.placement(v,2);
        if(blocked)v.setAlpha(v.getAlpha()*.5f);
        action(v,()->open(a));hold(v,()->go("App",a.pkg));
    }
    private boolean cancelTouch(MotionEvent event){
        MotionEvent cancel=MotionEvent.obtain(event);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
        priorTap=0;
        return true;
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_CANCEL){tracking=false;priorTap=0;}
        boolean drawer=is("All apps");
        View surface=drawer?list:scroll;
        if((is("Home") || drawer) && surface!=null){
            if(action==MotionEvent.ACTION_DOWN){
                x=e.getX();y=e.getY();start=e.getEventTime();
                blankDown=false;multi=false;tracking=true;touchRoute=route();
                if(drawer){
                    int[] location=new int[2];
                    list.getLocationInWindow(location);
                    tracking=y>=location[1];
                }
                startedAtTop=!surface.canScrollVertically(-1);
                startedAtBottom=!surface.canScrollVertically(1);
            }else if(action==MotionEvent.ACTION_POINTER_DOWN){
                multi=true;priorTap=0;
            }else if(action==MotionEvent.ACTION_UP && tracking && touchRoute==route()){
                tracking=false;
                if(multi)return cancelTouch(e);
                float dx=e.getX()-x,dy=e.getY()-y;
                long duration=e.getEventTime()-start;
                float density=getResources().getDisplayMetrics().density;
                int which=LauncherRules.swipe(dx/density,dy/density,duration,extras.sensitivity(dx,dy,drawer),
                        drawer,startedAtTop,startedAtBottom);
                if(which!=LauncherRules.NONE){
                    cancelTouch(e);
                    if(drawer){feedback(surface);onBackPressed();}
                    else{
                        int act=(which==0 && num("mode",0)==1)?1:num("gesture"+which,defaults[which]);
                        if(act!=0)feedback(surface);
                        doGesture(act,which);
                    }
                    return true;
                }
                ViewConfiguration config=ViewConfiguration.get(this);
                if(!drawer && blankDown && num("gesture4",0)>0 && duration<230 &&
                        Math.hypot(dx,dy)<=config.getScaledTouchSlop()){
                    if(priorTap!=0 && LauncherRules.doubleTap(e.getEventTime()-priorTap,x-tapX,y-tapY,
                            ViewConfiguration.getDoubleTapTimeout(),config.getScaledDoubleTapSlop())){
                        cancelTouch(e);feedback(surface);doGesture(num("gesture4",0),4);return true;
                    }
                    priorTap=e.getEventTime();tapX=x;tapY=y;
                }else priorTap=0;
                // Suppress accidental clicks after a diagonal drag or a slow swipe.
                if(Math.hypot(dx,dy)>2*config.getScaledTouchSlop() &&
                        !surface.canScrollVertically(1) && !surface.canScrollVertically(-1))return cancelTouch(e);
            }
        }
        return super.dispatchTouchEvent(e);
    }
    void feedback(View surface){
        if(on("feedback",false))surface.performHapticFeedback(new int[]{HapticFeedbackConstants.CLOCK_TICK,
            HapticFeedbackConstants.VIRTUAL_KEY,HapticFeedbackConstants.LONG_PRESS}[num("strength",0)]);
    }
    void doGesture(int act,int which){
        if(act==7){
            String pkg=p.getString("target"+which,"");
            if(on("hide:"+pkg,false))say("App hidden in this profile");
            else open(find(pkg));
        }
        else gesture(act);
    }
    void gesture(int n){
        switch(n){
            case 1:go("All apps");break;
            case 2:go("Settings");break;
            case 3:external(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));break;
            case 4:external(new Intent(AlarmClock.ACTION_SHOW_ALARMS));break;
            case 5:external(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN,Intent.CATEGORY_APP_CALENDAR));break;
            case 6:go("App timers");break;
            case 8:if(!guard.route("Profiles",""))profiles.quick();break;
            case 9:case 10:
                if(n==9&&Build.VERSION.SDK_INT<28){say("Lock requires Android 9");return;}
                if(!TimerService.shortcut(n==9))go("Permissions");
                break;
        }
    }
    void drawer(){
        LinearLayout outer=col();outer.setBackgroundColor(bg);
        outer.setPadding(0,dp(14),0,0);outer.setFocusableInTouchMode(true);
        if(on("search",true)||on("only",false)){
            LinearLayout bar=new LinearLayout(this);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            search=new EditText(this);ink(search,query,20,fg);search.setSingleLine(true);
            search.setHint("Search apps");search.setHintTextColor(dim);
            search.setContentDescription("Search apps");
            search.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            search.setBackground(null);search.setPadding(dp(26),0,dp(6),0);
            search.setSelection(query.length());
            bar.addView(search,new LinearLayout.LayoutParams(0,dp(60),1));
            clearSearch=new TextView(this);ink(clearSearch,"Clear",15,accent);
            clearSearch.setPadding(dp(12),0,dp(26),0);
            action(clearSearch,()->{search.setText("");search.requestFocus();});
            bar.addView(clearSearch,new LinearLayout.LayoutParams(H,dp(52)));
            outer.addView(bar,new LinearLayout.LayoutParams(W,H));
            search.addTextChangedListener(new TextWatcher(){
                public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                public void onTextChanged(CharSequence s,int start,int before,int count){}
                public void afterTextChanged(Editable e){
                    if(is("All apps") && search!=null && search.getText()==e){
                        query=e.toString();matches(false);
                    }
                }
            });
            search.setOnEditorActionListener((v,action,e)->{
                if(adapter!=null && adapter.first!=null && !query.trim().isEmpty()
                        && (e==null || e.getAction()==KeyEvent.ACTION_UP))open(adapter.first);
                return true;
            });
        }else query="";
        if(on("jump",false)&&!on("only",false)){
            TextView jump=new TextView(this);ink(jump,"Jump to letter",15,accent);
            jump.setPadding(dp(26),0,dp(26),0);action(jump,extras::jump);
            outer.addView(jump,new LinearLayout.LayoutParams(W,dp(48)));
        }
        list=new ListView(this);
        list.setDivider(null);list.setCacheColorHint(Color.TRANSPARENT);
        list.setVerticalScrollBarEnabled(on("scroll",false));
        list.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list.setPadding(0,dp(6),0,dp(36));list.setClipToPadding(false);
        list.setSelector(new ColorDrawable((fg&0xffffff)|0x16000000));
        adapter=new DrawerAdapter();list.setAdapter(adapter);
        list.setOnItemClickListener((parent,v,index,id)->{
            if(adapter==null || index>=adapter.getCount())return;
            Object row=adapter.getItem(index);
            if(row instanceof Entry)open((Entry)row);
            else if(row==DrawerAdapter.SETTINGS)go("Settings");
        });
        list.setOnItemLongClickListener((parent,v,index,id)->{
            if(adapter==null || index>=adapter.getCount())return false;
            Object row=adapter.getItem(index);
            if(!(row instanceof Entry))return false;
            go("App",((Entry)row).pkg);return true;
        });
        outer.addView(list,new LinearLayout.LayoutParams(W,0,1));
        setContentView(outer);matches(true);
        if(search!=null && (on("keyboard",false)||on("only",false)||!query.isEmpty())){
            EditText input=search;
            input.requestFocus();input.postDelayed(()->{
                if(search==input && active && input.hasFocus())
                    getSystemService(InputMethodManager.class).showSoftInput(input,InputMethodManager.SHOW_IMPLICIT);
            },150);
        }else outer.requestFocus();
    }

    // The list owns the row views. Filtering rebuilds only the ordered data.
    final class DrawerAdapter extends BaseAdapter {
        static final String SETTINGS="Settings";
        final ArrayList<Object> rows=new ArrayList<>();
        Entry first;
        public int getCount(){return rows.size();}
        public Object getItem(int i){return rows.get(i);}
        public long getItemId(int i){return i;}
        public boolean areAllItemsEnabled(){return false;}
        public boolean isEnabled(int i){return rows.get(i) instanceof Entry || rows.get(i)==SETTINGS;}
        public int getViewTypeCount(){return 2;}
        public int getItemViewType(int i){return rows.get(i) instanceof Entry?0:1;}
        public View getView(int i,View recycled,ViewGroup parent){
            TextView v=recycled==null?new TextView(Home.this):(TextView)recycled;
            Object row=rows.get(i);
            int m=dp(26);
            if(row instanceof Entry){
                Entry a=(Entry)row;
                String extra=on("indicators",false)&&t.timed(a.pkg)?"   ·   "+remaining(a.pkg):"";
                ink(v,a.name+extra,num("size",23),t.blocked(a.pkg)?small:fg);
                int pad=dp(num("space",12));
                v.setPadding(m,pad,m,pad);v.setMinHeight(dp(48));
                v.setLetterSpacing(num("letters",0)/100f);
            }else{
                String text=(String)row;
                boolean header=text.codePointCount(0,text.length())==1;
                ink(v,text,header?12:16,row==SETTINGS?accent:dim);
                v.setLetterSpacing(header?.12f:0);
                v.setMinHeight(dp(header?38:52));
                v.setPadding(m,dp(header?18:12),m,dp(header?6:12));
            }
            return v;
        }
    }
    void matches(boolean restore){
        if(adapter==null)return;
        if(clearSearch!=null)clearSearch.setVisibility(query.isEmpty()?View.GONE:View.VISIBLE);
        String key=LauncherRules.key(query);
        List<Entry> exact=new ArrayList<>(),prefix=new ArrayList<>(),other=new ArrayList<>();
        for(Entry a:apps){
            int rank=LauncherRules.rank(a.nameKey,a.originalKey,key,on("hide:"+a.pkg,false),
                !key.isEmpty() && on("exclude:"+a.pkg,false));
            if(rank==0)exact.add(a);
            else if(rank==1)prefix.add(a);
            else if(rank==2)other.add(a);
        }
        exact.addAll(prefix);exact.addAll(other);
        boolean empty=key.isEmpty()&&on("only",false);
        if(empty)exact.clear();
        if(key.isEmpty())extras.ordered(exact);
        extras.single(exact,key,restore);
        adapter.rows.clear();
        adapter.first=exact.isEmpty()?null:exact.get(0);
        boolean categories=num("order",0)==2;
        boolean headings=key.isEmpty()&&(categories||num("order",0)==0&&on("headers",true));
        String last="";
        for(Entry a:exact){
            if(headings&&!a.name.isEmpty()){
                String group=categories?extras.category(a):a.name.substring(0,a.name.offsetByCodePoints(0,1)).toUpperCase(Locale.getDefault());
                if(!last.equals(group)){adapter.rows.add(group);last=group;}
            }
            adapter.rows.add(a);
        }
        if(exact.isEmpty())adapter.rows.add(empty?"Type to search":loaded?"No matching apps":"Loading apps…");
        if(on("shortcut",true))adapter.rows.add(DrawerAdapter.SETTINGS);
        adapter.notifyDataSetChanged();
        if(!restore){route().scroll=0;route().offset=0;}
        list.setSelectionFromTop(Math.min(route().scroll,adapter.getCount()-1),route().offset);
    }

    interface Choice {void pick(int i);}
    interface Input {boolean save(String s);}
    void menu(String title,String[] values,int selected,Choice choose){
        modal=new AlertDialog.Builder(this,dialogStyle).setTitle(title)
            .setSingleChoiceItems(values,selected,(d,i)->{d.dismiss();choose.pick(i);})
            .setNegativeButton("Cancel",null).show();
    }
    void confirm(String title,String message,String yes,Runnable r){
        modal=new AlertDialog.Builder(this,dialogStyle).setTitle(title).setMessage(message)
            .setNegativeButton("Cancel",null).setPositiveButton(yes,(d,i)->r.run()).show();
    }
    void input(String name,String value,boolean number,Input callback){
        EditText v=new EditText(this);v.setSingleLine(true);
        v.setInputType(number?InputType.TYPE_CLASS_NUMBER:InputType.TYPE_CLASS_TEXT);
        v.setFilters(new InputFilter[]{new InputFilter.LengthFilter(number?4:48)});
        v.setText(value);v.selectAll();v.setTextColor(fg);v.setPadding(dp(24),dp(16),dp(24),dp(16));
        AlertDialog d=new AlertDialog.Builder(this,dialogStyle).setTitle(name).setView(v)
            .setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        modal=d;d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(q->{
            if(callback.save(v.getText().toString().trim()))d.dismiss();
            else v.setError(number?"Enter a value from 1 to 1440":"Enter a valid value");
        });
        v.requestFocus();d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    }
    void redraw(){rememberScroll();render();}
    void custom(){if(num("mode",0)!=1)put("mode",2);}
    void toggle(String name,String key,boolean def){
        boolean b=on(key,def);
        row(name,b?"On":"Off",()->{
            p.edit().putBoolean(key,!b).apply();
            if(is("Visibility"))custom();
            redraw();
        });
    }
    void choice(String name,String key,String[] list,int def){
        int n=num(key,def);
        row(name,list[n],()->menu(name,list,n,i->{put(key,i);redraw();}));
    }
    void slider(String name,String key,int low,int high,int def,boolean sizePreview){
        int old=num(key,def);
        TextView val=text(name+"   "+old,17,fg);val.setMinHeight(dp(44));
        TextView sample=sizePreview?text(key.equals("clockSize")?"09:41":key.equals("dateSize")?"Thursday, 31 December":"Messages",old,dim):null;
        if(sample!=null)sample.setGravity(align);
        SeekBar bar=new SeekBar(this);bar.setMax(high-low);bar.setProgress(old-low);
        bar.setContentDescription(name);bar.setMinimumHeight(dp(46));
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        bar.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
            public void onProgressChanged(SeekBar b,int i,boolean user){
                if(!user)return;
                put(key,i+low);val.setText(name+"   "+(i+low));
                if(sample!=null)sample.setTextSize(i+low);
                design.update();
            }
        });
        add(bar);space(8);
    }
    void settings(){
        link("Search settings",()->go("Search settings"));
        row("Profiles",profiles.store.name(profiles.store.active()),()->go("Profiles"));
        section("Personalise");
        link("Live preview",()->go("Live preview"));
        for(String n:new String[]{"Wallpaper","Appearance","Styles","Home screen","App drawer","Visibility","Gestures","Accessibility"})link(n,()->go(n));
        section("Manage");
        for(String n:new String[]{"Favourites","Apps","Hidden apps","App timers","Digital wellbeing","Strict focus","Screen time","Privacy","Backup and restore","Permissions","Diagnostics","Advanced"})link(n,()->go(n));
        space(26);link("Back to home",this::root);
        if(!isDefault())link("Set as default launcher",this::makeDefault);
    }
    void appearance(){
        link("Live preview",()->go("Live preview"));
        link("Wallpaper",()->go("Wallpaper"));
        link("Imported fonts",()->go("Imported fonts"));
        toggle("Subtle transitions","fade",false);
        int theme=num("theme",0);
        row("Theme",themes[theme],()->menu("Theme",themes,theme,i->{
            p.edit().putInt("theme",i).remove("canvas").apply();redraw();
        }));
        choice("Typeface","font",fonts,0);toggle("Bold text","bold",false);
        choice("Home alignment","align",aligns,0);
        section("Type sizes");
        slider("App names","size",14,38,23,true);
        slider("Clock","clockSize",24,112,72,true);
        slider("Date","dateSize",12,30,17,true);
        section("Spacing");
        slider("Letter spacing","letters",-4,14,0,false);
        slider("App padding","space",4,28,12,false);
        slider("Side margins","margin",12,60,30,false);
    }
    void layout(){
        int mode=num("mode",0);
        row("Mode",modes[mode],()->menu("Home mode",modes,mode,i->{
            put("mode",i);
            if(i==0)p.edit().putBoolean("clock",true).putBoolean("date",true).putBoolean("showFav",true)
                .putBoolean("battery",false).putBoolean("music",false).putBoolean("status",false).putBoolean("indicators",false).apply();
            redraw();
        }));
        hint("Blank hides all home content. Hold empty space for Settings or swipe up for apps.");
        choice("Favourites position","pos",positions,2);
        link("Manage favourites",()->go("Favourites"));
        toggle("Lock favourites","lock",false);
        toggle("24-hour clock","24",true);
        choice("Date format","format",days,0);
        link("Feature visibility",()->go("Visibility"));
        link("View home",this::root);
    }
    void visibility(){
        section("Home");
        if(num("mode",0)==1)hint("Blank mode hides these items. Choose Custom in Home screen to see them again.");
        toggle("Clock","clock",true);toggle("Date","date",true);toggle("Favourites","showFav",true);
        toggle("Battery percentage","battery",false);toggle("Status bar","status",false);
        toggle("Time remaining","indicators",false);
        music.settings();
        section("App drawer");
        toggle("Search","search",true);toggle("Open keyboard","keyboard",false);
        toggle("Alphabet headings","headers",true);toggle("Scroll indicator","scroll",false);
        toggle("Settings shortcut","shortcut",true);
        link("Manage hidden apps",()->go("Hidden apps"));
    }
    void gestures(){
        hint("Hold empty space for Settings. A custom hold adds an action alongside Settings. Double tap works on empty space. Blank mode keeps swipe up for all apps.");
        choice("Swipe sensitivity","sensitivity",new String[]{"Low","Normal","High"},1);
        toggle("Gesture haptics","feedback",false);
        extras.gestures();
        section("Actions");
        for(int i=0;i<gestures.length;i++){
            final int k=i;
            int n=num("gesture"+k,defaults[k]);
            row(gestures[k],n==7?label(p.getString("target"+k,"")):swipes[n],
                ()->menu(gestures[k],swipes,n,j->{
                    if(k==5&&j==0){say("Holding empty space keeps Settings available");return;}
                    if(j==7)go("Choose app",""+k);
                    else{put("gesture"+k,j);redraw();}
                }));
        }
    }
    void favourites(){
        if(on("lock",false))hint("Unlock favourites under Home screen to make changes.");
        else hint("Tap an app to move or remove it. Hold its name on Home for more options.");
        for(String pkg:fav)if(find(pkg)!=null)link(label(pkg),()->{
            if(on("lock",false))return;
            menu(label(pkg),new String[]{"Move up","Move down","Remove from home","Space after"},-1,i->{
                int n=fav.indexOf(pkg),to=n+(i==0?-1:1);
                if(i==3){wellbeing.number("Extra space (dp)",num("gap:"+pkg,0),0,120,gap->{put("gap:"+pkg,gap);redraw();});return;}
                if(i==2)fav.remove(pkg);
                else if(to>=0&&to<fav.size())Collections.swap(fav,n,to);
                saveFav();redraw();
            });
        });
        if(!on("lock",false))link("Add favourite",()->go("Add favourite"));
    }
    void picker(String page,String arg){
        int count=0;
        if(is("Apps")){
            hint("Select an app to rename it, hide it or manage its timer.");
            link("Refresh apps",()->{loadApps();say("Refreshing apps");});
        }
        if(is("Hidden apps"))hint("Tap a name to open or unhide it. This list affects Still only.");
        if(is("Add timer"))hint("System settings, Home and phone calls stay available.");
        for(Entry a:apps){
            String pkg=a.pkg;
            boolean hidden=on("hide:"+pkg,false);
            if(is("Hidden apps")&&!hidden || is("Add favourite")&&(fav.contains(pkg)||hidden)
                ||is("Add timer")&&(t.exempt.contains(pkg)||t.personal(pkg))||is("Choose app")&&hidden)continue;
            count++;
            row(a.name,hidden?"Hidden":null,()->{
                switch(page){
                    case "Hidden apps":menu(a.name,new String[]{"Open","Show in drawer"},-1,choice->{
                        if(choice==0)open(a);else{p.edit().remove("hide:"+pkg).apply();redraw();}
                    });break;
                    case "Add favourite":fav.add(pkg);saveFav();onBackPressed();break;
                    case "Choose app":p.edit().putString("target"+arg,pkg).putInt("gesture"+arg,7).apply();onBackPressed();break;
                    case "Add timer":stack.remove(stack.size()-1);stack.add(new Route("Timer",pkg));render();break;
                    default:go("App",pkg);
                }
            });
        }
        if(count==0)hint("No apps here.");
    }
    void options(String pkg){
        Entry a=find(pkg);
        if(a==null){hint("This app is no longer installed.");return;}
        hint(a.raw.equals(a.name)?pkg:a.raw);
        boolean hidden=on("hide:"+pkg,false);
        if(!hidden&&!on("lock",false))link(fav.contains(pkg)?"Remove favourite":"Add to favourites",()->{
            if(!fav.remove(pkg))fav.add(pkg);saveFav();redraw();
        });
        link("Rename",()->input("Name · clear to reset",a.name,false,s->{
            p.edit().putString("name:"+pkg,s.isEmpty()?null:s).apply();indexApps();redraw();return true;
        }));
        link(hidden?"Unhide app":"Hide app",()->{
            p.edit().putBoolean("hide:"+pkg,!hidden).apply();
            if(!hidden){fav.remove(pkg);saveFav();}
            redraw();
        });
        link("Drawer order and category",()->extras.edit(a));
        link("Opening message",()->input("Reminder · clear to remove",p.getString("remind:"+pkg,""),false,s->{p.edit().putString("remind:"+pkg,s.isEmpty()?null:s).apply();return true;}));
        toggle("Exclude from search","exclude:"+pkg,false);
        if(!t.exempt.contains(pkg))link(t.timed(pkg)?"Manage timer":"Set timer",()->go("Timer",pkg));
        link("Android app info",()->external(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+pkg))));
    }

    String duration(long ms){
        long s=Math.max(0,ms/1000);
        return s<60?s+" sec":s<3600?s/60+" min":s/3600+" h "+s/60%60+" min";
    }
    String remaining(String pkg){return wellbeing.remaining(pkg);}
    void service(){
        if(!isDefault())link("Make Still your home",this::makeDefault);
        row("Timer access",TimerService.running?"On":"Off",()->{
            if(TimerService.running)external(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            else confirm("Allow timer access?",
                "Still uses Android Accessibility to detect the active app, count time in selected apps and return you home at your limits. Optional screen time records app usage and unlocks. Optional Ignore history records daily totals. Lock and notification gestures use system actions. It does not read screen contents or send data off this phone.\n\nEnable Still app timers in Accessibility settings. You can turn it off there anytime.",
                "Open settings",()->external(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        });
        if(!TimerService.running)hint("Timers won’t count usage or interrupt other apps until you enable access.");
    }
    void advanced(){
        row("Default home",isDefault()?"Still":"Change",this::makeDefault);
        service();
        link("Reset a section",()->go("Reset sections"));
        link("Reset appearance",()->confirm("Reset appearance?","Keep favourites, hidden apps and timers.","Reset",()->{
            design.reset();redraw();
        }));
        link("Reset Still",()->confirm("Reset Still?","This clears your settings, favourites, app timers and usage. Installed apps stay on your phone.","Reset",()->{
            for(String id:design.fonts())Transfer.font(this,id).delete();
            design.cache.clear();
            t.journal.data.edit().clear().apply();p.edit().clear().apply();extras.presets.edit().clear().apply();walls.cleanup();profiles.sync(false);indexApps();stack.subList(1,stack.size()).clear();go("Welcome");
        }));
        section("About");
        hint("Still  "+BuildConfig.VERSION_NAME+"\nOffline launcher for Android. Settings and timer data stay on your phone.");
    }
}



