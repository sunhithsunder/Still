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
import java.time.*;
import java.time.format.DateTimeFormatter;

public class Home extends Activity {
    static final int W=-1,H=-2;
    static final String[] themes={"Black","Charcoal","Paper","White"};
    static final String[] fonts={"Sans","Serif","Mono","Light"};
    static final String[] aligns={"Left","Centre","Right"};
    static final String[] positions={"Top","Centre","Bottom"};
    static final String[] swipes={"Off","All apps","Settings","Camera","Clock","Calendar","App timers","Choose app"};
    static final String[] days={"EEEE, d MMMM","EEE, d MMM","d MMMM yyyy","dd / MM / yyyy"};
    static final String[] modes={"Essential","Blank","Custom"};
    static final String[] gestures={"Swipe up","Swipe down","Swipe left","Swipe right","Double tap"};
    static final int[] defaults={1,2,3,0,0};
    static class Entry {
        String pkg,raw,name;
        ComponentName id;
        Entry(ResolveInfo r,PackageManager pm,SharedPreferences p){
            pkg=r.activityInfo.packageName;
            id=new ComponentName(pkg,r.activityInfo.name);
            raw=r.loadLabel(pm).toString();
            name=p.getString("name:"+pkg,raw);
        }
    }
    static class Route {
        String name,arg;
        int scroll;
        Route(String n,String a){name=n;arg=a;}
    }
    final ArrayList<Entry> apps=new ArrayList<>();
    final ArrayList<String> fav=new ArrayList<>();
    final ArrayList<Route> stack=new ArrayList<>();
    SharedPreferences p;
    Timers t;
    PackageManager pm;
    int fg,bg,dim,accent,small,align,dialogStyle;
    Typeface face;
    LinearLayout box;
    ScrollView scroll;
    AlertDialog modal;
    EditText search;
    boolean active;
    String query="";
    float x,y,tapX,tapY;
    boolean startedAtTop,startedAtBottom;
    long start,priorTap;
    final Handler handler=new Handler(Looper.getMainLooper());

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        pm=getPackageManager(); t=new Timers(this); p=t.p;
        refresh();
        stack.add(new Route("Home",""));
        if(!p.getBoolean("welcome",false)) stack.add(new Route("Welcome",""));
        if(state!=null && p.getBoolean("welcome",false)){
            ArrayList<String> history=state.getStringArrayList("history");
            if(history!=null)for(int i=0;i+1<history.size();i+=2)
                stack.add(new Route(history.get(i),history.get(i+1)));
        }
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);
        ArrayList<String> history=new ArrayList<>();
        for(int i=1;i<stack.size();i++){history.add(stack.get(i).name);history.add(stack.get(i).arg);}
        b.putStringArrayList("history",history);
    }
    @Override protected void onNewIntent(Intent i){
        super.onNewIntent(i);setIntent(i);
        if(modal!=null)modal.dismiss();
        if(p.getBoolean("welcome",false)) root();
        if(active) resumeBlock();
    }
    @Override protected void onResume(){
        super.onResume();active=true;refresh();
        if(!resumeBlock()) render();
        handler.post(pulse);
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
    @Override protected void onPause(){active=false;handler.removeCallbacks(pulse);super.onPause();}
    @Override protected void onDestroy(){if(modal!=null)modal.dismiss();super.onDestroy();}
    final Runnable pulse=new Runnable(){
        public void run(){
            if(!active)return;
            if(is("Home") && (on("battery",false) || on("indicators",false)))render();
            else if(is("Time")&&!t.blocked(route().arg))root();
            handler.postDelayed(this,15000);
        }
    };
    void refresh(){
        apps.clear();fav.clear();
        HashSet<String> seen=new HashSet<>();
        Intent q=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for(ResolveInfo r:pm.queryIntentActivities(q,0)){
            String id=r.activityInfo.packageName;
            if(!id.equals(getPackageName())&&seen.add(id))apps.add(new Entry(r,pm,p));
        }
        Collator c=Collator.getInstance();
        apps.sort((a,b)->c.compare(a.name,b.name));
        if(!p.contains("fav")){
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
    Entry find(String pkg){for(Entry a:apps)if(a.pkg.equals(pkg))return a;return null;}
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
    void go(String name,String arg){
        if(scroll!=null)route().scroll=scroll.getScrollY();
        if(name.equals("All apps"))query="";
        stack.add(new Route(name,arg));render();
    }
    void root(){stack.subList(1,stack.size()).clear();route().scroll=0;render();}
    @Override public void onBackPressed(){
        if(is("Welcome")){welcomeDone();return;}
        if(is("Home")){if(!isDefault())moveTaskToBack(true);return;}
        if(stack.size()>1)stack.remove(stack.size()-1);
        render();
    }
    void welcomeDone(){p.edit().putBoolean("welcome",true).apply();root();}
    void colours(){
        int theme=num("theme",0);
        boolean light=theme>1;
        bg=new int[]{0xff000000,0xff17191a,0xfff3efe5,0xffffffff}[theme];
        fg=light?0xff20221f:0xfff2f2ef;
        dim=light?0xff60645f:0xffa1a5a4;
        accent=light?0xff356854:0xffb6d9c7;
        small=light?0xff777973:0xff898d8c;
        face=Typeface.create(new String[]{"sans-serif","serif","monospace","sans-serif-light"}[num("font",0)],
            on("bold",false)?Typeface.BOLD:Typeface.NORMAL);
        align=new int[]{Gravity.LEFT,Gravity.CENTER_HORIZONTAL,Gravity.RIGHT}[num("align",0)];
        dialogStyle=light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert;
        Window w=getWindow();
        w.setBackgroundDrawable(new ColorDrawable(bg));w.setStatusBarColor(bg);w.setNavigationBarColor(bg);
        w.getDecorView().setSystemUiVisibility(light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
        if(is("Home")&&!on("status",false))w.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        else w.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
    }
    LinearLayout col(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    void add(View v){box.addView(v,new LinearLayout.LayoutParams(W,H));}
    void space(int n){box.addView(new Space(this),new LinearLayout.LayoutParams(W,dp(n)));}
    void flex(){box.addView(new Space(this),new LinearLayout.LayoutParams(W,0,1));}
    void ink(TextView v,String s,int size,int color){
        v.setText(s);v.setTextColor(color);v.setTextSize(size);v.setTypeface(face);
        v.setIncludeFontPadding(false);v.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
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
    void title(String s){TextView a=text(s,34,fg);a.setLetterSpacing(-.035f);space(24);}
    void render(){
        if(isFinishing())return;
        if(search!=null){
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(),0);
            search=null;
        }
        colours();scroll=new ScrollView(this);scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);scroll.setVerticalScrollBarEnabled(on("scroll",false));
        box=col();scroll.addView(box,new ScrollView.LayoutParams(W,H));
        int margin=dp(is("Home")?num("margin",30):26);
        box.setPadding(margin,dp(is("Home")?48:18),margin,dp(36));
        setContentView(scroll);
        if(is("Home")){home();return;}
        if(is("All apps")){drawer();return;}
        String page=route().name, id=route().arg;
        if(!is("Welcome")&&!is("Time")){
            TextView back=text("Back",16,dim);back.setMinHeight(dp(48));action(back,this::onBackPressed);space(12);
            title(is("App")||is("Timer")?label(id):page);
        }
        switch(page){
            case "Welcome":welcome();break;
            case "Settings":settings();break;
            case "Appearance":appearance();break;
            case "Home screen":layout();break;
            case "Visibility":visibility();break;
            case "Gestures":gestures();break;
            case "Favourites":favourites();break;
            case "Apps":case "Hidden apps":case "Add timer":case "Choose app":case "Add favourite":picker(page,id);break;
            case "App":options(id);break;
            case "App timers":timers();break;
            case "Timer":timer(id);break;
            case "Time":expired(id);break;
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
        root();
        external(Intent.makeMainActivity(a.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }
    void clock(String format,int size,int color,Runnable r){
        TextClock v=new TextClock(this);ink(v,"",size,color);
        v.setFormat12Hour(format);v.setFormat24Hour(format);v.setGravity(align|Gravity.CENTER_VERTICAL);
        v.setMinHeight(dp(48));v.setMaxLines(1);v.setAutoSizeTextTypeUniformWithConfiguration(12,size,1,TypedValue.COMPLEX_UNIT_SP);
        add(v);action(v,r);hold(v,()->go("Settings"));
    }
    void home(){
        box.setClickable(true);
        hold(box,()->go("Settings"));
        int mode=num("mode",0);
        if(mode==1)return;
        if(on("clock",true))clock(on("24",true)?"HH:mm":"h:mm a",num("clockSize",72),fg,()->gesture(4));
        if(on("date",true))clock(days[num("format",0)],num("dateSize",17),dim,()->gesture(5));
        int pos=num("pos",2);
        if(pos!=0)flex();space(22);
        if(on("showFav",true))for(String id:fav){
            Entry a=find(id);
            if(a!=null&&!on("hide:"+id,false))item(a,true);
        }
        if(pos!=2)flex();
        if(on("battery",false)){
            int battery=getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            if(battery>=0&&battery<=100){
                space(22);
                TextView v=text(battery+"%",14,dim);v.setGravity(align);
            }
        }
    }
    void item(Entry a,boolean home){
        boolean blocked=t.blocked(a.pkg);
        String extra="";
        if(on("indicators",false)&&t.limit(a.pkg)>0)extra="   ·   "+remaining(a.pkg);
        int size=num("size",23),color=blocked?small:fg;
        TextView v;
        if(home){
            v=new FavouriteLabel(this);
            ink(v,a.name,size,color);
            LinearLayout.LayoutParams content=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            content.gravity=align;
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
                group.setGravity(align|Gravity.CENTER_VERTICAL);
                group.setBaselineAligned(false);
                group.addView(v,new LinearLayout.LayoutParams(H,H));
                TextView timer=new TextView(this);
                ink(timer,extra,size,color);
                timer.setLetterSpacing(num("letters",0)/100f);
                group.addView(timer,new LinearLayout.LayoutParams(H,H));
                box.addView(group,content);
            }
        }else{
            v=text(a.name+extra,size,color);
        }
        v.setMinHeight(dp(48));int pad=dp(num("space",12));
        v.setPadding(0,pad,0,pad);v.setLetterSpacing(num("letters",0)/100f);
        v.setGravity((home?align:Gravity.START)|Gravity.CENTER_VERTICAL);
        action(v,()->open(a));hold(v,()->go("App",a.pkg));
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(is("Home") || is("All apps")){
            int what=e.getActionMasked();
            if(what==MotionEvent.ACTION_DOWN){
                x=e.getX();y=e.getY();start=e.getEventTime();
                startedAtTop=!scroll.canScrollVertically(-1);
                startedAtBottom=!scroll.canScrollVertically(1);
            }
            else if(what==MotionEvent.ACTION_UP){
                float dx=e.getX()-x,dy=e.getY()-y;
                boolean vertical=Math.abs(dy)>Math.abs(dx);
                boolean drawer=is("All apps");
                boolean swipe=Math.max(Math.abs(dx),Math.abs(dy))>dp(62)&&e.getEventTime()-start<650;
                if(swipe && (drawer?(vertical && dy>0 && startedAtTop):
                        (!vertical||(dy<0?startedAtBottom:startedAtTop)))){
                    MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);cancel.recycle();
                    if(drawer)onBackPressed();
                    else{
                        int which=vertical?(dy<0?0:1):(dx<0?2:3);
                        int act=(which==0 && num("mode",0)==1)?1:num("gesture"+which,defaults[which]);
                        doGesture(act,which);
                    }
                    return true;
                }
                if(!drawer && !swipe && num("gesture4",0)>0 && e.getEventTime()-start<230 && Math.abs(dx)+Math.abs(dy)<dp(15)){
                    if(priorTap>0 && e.getEventTime()-priorTap<300 && Math.abs(x-tapX)+Math.abs(y-tapY)<dp(48)){
                        MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);cancel.recycle();
                        priorTap=0;doGesture(num("gesture4",0),4);return true;
                    }
                    priorTap=e.getEventTime();tapX=x;tapY=y;
                }
            }
        }
        return super.dispatchTouchEvent(e);
    }
    void doGesture(int act,int which){
        if(act==7)open(find(p.getString("target"+which,"")));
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
        }
    }
    void drawer(){
        LinearLayout outer=col();outer.setBackgroundColor(bg);
        outer.setPadding(0,dp(14),0,0);outer.setFocusableInTouchMode(true);
        if(on("search",true)){
            search=new EditText(this);ink(search,query,20,fg);search.setSingleLine(true);
            search.setHint("Search apps");search.setHintTextColor(dim);
            search.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            search.setBackground(null);search.setPadding(dp(26),0,dp(26),0);
            search.setSelection(query.length());outer.addView(search,new LinearLayout.LayoutParams(W,dp(60)));
            search.addTextChangedListener(new TextWatcher(){
                public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                public void onTextChanged(CharSequence s,int start,int before,int count){}
                public void afterTextChanged(Editable e){
                    if(is("All apps")){query=e.toString();route().scroll=0;matches();}
                }
            });
            search.setOnEditorActionListener((v,action,e)->{
                for(Entry a:apps)if(match(a)){open(a);break;}
                return true;
            });
        }else query="";
        ((ViewGroup)scroll.getParent()).removeView(scroll);
        outer.addView(scroll,new LinearLayout.LayoutParams(W,0,1));
        setContentView(outer);matches();
        if(search!=null && (on("keyboard",false)||!query.isEmpty())){
            search.requestFocus();search.postDelayed(()->{
                if(search!=null && active)getSystemService(InputMethodManager.class).showSoftInput(search,InputMethodManager.SHOW_IMPLICIT);
            },150);
        }else outer.requestFocus();
    }
    boolean match(Entry a){
        if(on("hide:"+a.pkg,false))return false;
        String key=query.toLowerCase(Locale.getDefault()).trim();
        return key.isEmpty()||(!on("exclude:"+a.pkg,false) && (a.raw+" "+a.name).toLowerCase(Locale.getDefault()).contains(key));
    }
    void matches(){
        box.removeAllViews();String last="";
        for(Entry a:apps)if(match(a)){
            if(query.isEmpty()&&on("headers",true)&&!a.name.isEmpty()){
                String group=a.name.substring(0,a.name.offsetByCodePoints(0,1)).toUpperCase(Locale.getDefault());
                if(!last.equals(group)){section(group);last=group;}
            }
            item(a,false);
        }
        if(box.getChildCount()==0)hint("No matching apps");
        if(on("shortcut",true)){space(20);link("Settings",()->go("Settings"));}
        final ScrollView s=scroll;int top=query.isEmpty()?route().scroll:0;
        s.post(()->s.scrollTo(0,top));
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
            else v.setError("Enter a value from 1 to 1440");
        });
        v.requestFocus();d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    }
    void redraw(){route().scroll=scroll.getScrollY();render();}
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
            }
        });
        add(bar);space(8);
    }
    void settings(){
        String[] pages={"Appearance","Home screen","Visibility","Favourites","Apps","Hidden apps","App timers","Gestures","Advanced"};
        for(String n:pages)link(n,()->go(n));
        space(26);link("Back to home",this::root);
        if(!isDefault())link("Set as default launcher",this::makeDefault);
    }
    void appearance(){
        choice("Theme","theme",themes,0);choice("Typeface","font",fonts,0);toggle("Bold text","bold",false);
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
                .putBoolean("battery",false).putBoolean("status",false).putBoolean("indicators",false).apply();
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
        section("App drawer");
        toggle("Search","search",true);toggle("Open keyboard","keyboard",false);
        toggle("Alphabet headings","headers",true);toggle("Scroll indicator","scroll",false);
        toggle("Settings shortcut","shortcut",true);
        link("Manage hidden apps",()->go("Hidden apps"));
    }
    void gestures(){
        hint("Hold empty space to open Settings. Double tap works on empty space. In Blank mode, swiping up always opens all apps.");
        for(int i=0;i<gestures.length;i++){
            final int k=i;
            int n=num("gesture"+k,defaults[k]);
            row(gestures[k],n==7?label(p.getString("target"+k,"")):swipes[n],
                ()->menu(gestures[k],swipes,n,j->{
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
            menu(label(pkg),new String[]{"Move up","Move down","Remove from home"},-1,i->{
                int n=fav.indexOf(pkg),to=n+(i==0?-1:1);
                if(i==2)fav.remove(pkg);
                else if(to>=0&&to<fav.size())Collections.swap(fav,n,to);
                saveFav();redraw();
            });
        });
        if(!on("lock",false))link("Add favourite",()->go("Add favourite"));
    }
    void picker(String page,String arg){
        int count=0;
        if(is("Apps"))hint("Select an app to rename it, hide it or manage its timer.");
        if(is("Hidden apps"))hint("Tap a name to show it in the drawer again. Hiding an app does not secure it.");
        if(is("Add timer"))hint("System settings, Home and phone calls stay available.");
        for(Entry a:apps){
            String pkg=a.pkg;
            boolean hidden=on("hide:"+pkg,false);
            if(is("Hidden apps")&&!hidden || is("Add favourite")&&(fav.contains(pkg)||hidden)
                ||is("Add timer")&&(t.exempt.contains(pkg)||t.limit(pkg)>0)||is("Choose app")&&hidden)continue;
            count++;
            row(a.name,hidden?"Hidden":null,()->{
                switch(page){
                    case "Hidden apps":p.edit().remove("hide:"+pkg).apply();redraw();break;
                    case "Add favourite":fav.add(pkg);saveFav();onBackPressed();break;
                    case "Choose app":p.edit().putString("target"+arg,pkg).putInt("gesture"+arg,7).apply();onBackPressed();break;
                    case "Add timer":editLimit(pkg);break;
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
            p.edit().putString("name:"+pkg,s.isEmpty()?null:s).apply();refresh();redraw();return true;
        }));
        link(hidden?"Unhide app":"Hide app",()->{
            p.edit().putBoolean("hide:"+pkg,!hidden).apply();
            if(!hidden){fav.remove(pkg);saveFav();}
            redraw();
        });
        toggle("Exclude from search","exclude:"+pkg,false);
        if(!t.exempt.contains(pkg))link(t.limit(pkg)>0?"Manage timer":"Set timer",()->go("Timer",pkg));
        link("Android app info",()->external(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+pkg))));
    }

    String duration(long ms){
        long s=Math.max(0,ms/1000);
        return s<60?s+" sec":s<3600?s/60+" min":s/3600+" h "+s/60%60+" min";
    }
    String remaining(String pkg){
        long r=t.state(pkg).remaining(t.limit(pkg));
        return r==Long.MAX_VALUE?"Paused":r==0?"Time’s up":duration(r)+" left";
    }
    void service(){
        if(!isDefault())link("Make Still your home",this::makeDefault);
        row("Timer access",TimerService.running?"On":"Off",()->{
            if(TimerService.running)external(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            else confirm("Allow timer access?",
                "Still uses Android Accessibility to see which app becomes active, count time in selected apps and return you home when a limit expires. It does not read screen contents or send data off this phone.\n\nEnable Still app timers in Accessibility settings. You can turn it off there anytime.",
                "Open settings",()->external(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        });
        if(!TimerService.running)hint("Timers won’t count usage or interrupt other apps until you enable access.");
    }
    void timers(){
        service();
        section("Daily limits");
        ArrayList<String> keys=new ArrayList<>();
        for(String key:p.getAll().keySet())if(key.startsWith("limit:"))keys.add(key.substring(6));
        keys.sort((a,b)->label(a).compareToIgnoreCase(label(b)));
        if(keys.isEmpty())hint("No limits yet. Add a timer here or hold an app name in the drawer.");
        for(String pkg:keys)row(label(pkg),remaining(pkg),()->go("Timer",pkg));
        link("Add timer",()->go("Add timer"));
        section("Preferences");
        choice("Expiry warning","warn",new String[]{"Off","1 minute","5 minutes"},1);
        String[] hours=new String[24];
        for(int i=0;i<24;i++)hours[i]=String.format(Locale.US,"%02d:00",i);
        choice("Daily reset","reset",hours,0);
        choice("Ignore delay","delay",new String[]{"None","5 seconds","10 seconds","30 seconds"},0);
        hint("Time counts across visits while the app is in use. Changing the reset hour may start a new day.");
    }
    interface Minutes {void set(int m);}
    void minutes(int initial,Minutes r){
        input("Minutes · 1 to 1440",""+initial,true,s->{
            int n;
            try{n=Integer.parseInt(s);}catch(NumberFormatException bad){return false;}
            if(n<1||n>1440)return false;
            r.set(n);return true;
        });
    }
    void editLimit(String pkg){
        minutes(t.limit(pkg)==0?30:t.limit(pkg),n->{
            t.set(pkg,n);
            if(is("Add timer"))onBackPressed();else redraw();
        });
    }
    void timer(String pkg){
        service();int min=t.limit(pkg);
        if(min==0){link("Set daily limit",()->editLimit(pkg));return;}
        Budget b=t.state(pkg);
        section("Today");
        text(remaining(pkg),26,fg);space(8);
        hint(duration(b.used)+" used today"+(b.extra>0?"   ·   "+duration(b.extra)+" extra":""));
        row("Edit daily limit",min+" min",()->editLimit(pkg));
        link(b.paused?"Resume timer":"Pause for today",()->{
            Budget now=t.state(pkg);now.paused=!now.paused;t.save(pkg,now);redraw();
        });
        link("Delete timer",()->confirm("Delete timer?",label(pkg)+" will no longer have a daily limit.","Delete",()->{
            t.remove(pkg);
            while(stack.size()>1&&(is("Timer")||is("Time")))stack.remove(stack.size()-1);
            render();
        }));
    }
    void expired(String pkg){
        flex();title("Time’s up.");
        text(label(pkg),24,fg);space(8);
        hint("You’ve spent "+duration(t.state(pkg).used)+" here today.\nResets at "+String.format(Locale.US,"%02d:00",num("reset",0))+".");
        space(28);
        TextView home=text("Go home",22,accent);home.setMinHeight(dp(60));action(home,this::root);
        TextView ignore=text("Ignore",16,dim);ignore.setMinHeight(dp(48));
        action(ignore,()->{
            int delay=new int[]{0,5,10,30}[num("delay",0)];
            if(delay==0){ignoreMenu(pkg);return;}
            ignore.setEnabled(false);
            new CountDownTimer(delay*1000,500){
                public void onTick(long ms){ignore.setText("Ignore in "+((ms+999)/1000)+"s");}
                public void onFinish(){
                    ignore.setEnabled(true);ignore.setText("Ignore");
                    if(active && ignore.isAttachedToWindow() && is("Time"))ignoreMenu(pkg);
                }
            }.start();
        });
        flex();
        TextView manage=text("Manage timer",14,dim);manage.setMinHeight(dp(48));action(manage,()->go("Timer",pkg));
    }
    void ignoreMenu(String pkg){
        menu("Ignore",new String[]{"5 minutes","10 minutes","15 minutes","Custom duration","For today"},-1,i->{
            if(i==3)minutes(20,m->grant(pkg,m));
            else grant(pkg,i==4?0:(i+1)*5);
        });
    }
    void grant(String pkg,int minutes){
        if(t.blocked(pkg)){
            Budget b=t.state(pkg);b.ignore(t.limit(pkg),minutes);t.save(pkg,b);
        }
        open(find(pkg));
    }
    void advanced(){
        row("Default home",isDefault()?"Still":"Change",this::makeDefault);
        service();
        link("Reset appearance",()->confirm("Reset appearance?","Keep favourites, hidden apps and timers.","Reset",()->{
            SharedPreferences.Editor e=p.edit();
            for(String key:new String[]{"theme","font","align","size","bold","margin","space","clockSize","dateSize","letters"})e.remove(key);
            e.apply();redraw();
        }));
        link("Reset Still",()->confirm("Reset Still?","This clears your settings, favourites, app timers and usage. Installed apps stay on your phone.","Reset",()->{
            p.edit().clear().apply();refresh();stack.subList(1,stack.size()).clear();go("Welcome");
        }));
        section("About");
        hint("Still  0.1.1\nOffline launcher for Android. Settings and timer data stay on your phone.");
    }
}
