package in.stillhome.launcher;

import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.os.CountDownTimer;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.*;
import java.util.*;

final class Wellbeing {
    final Home h;
    final Timers t;
    final SharedPreferences p;
    private static final String[] DAYS={"Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday"};
    Wellbeing(Home home){
        h=home;t=h.t;p=t.p;
    }
    void row(String title,String detail,Runnable r){h.row(title,detail,r);}
    void link(String title,Runnable r){h.link(title,r);}
    void go(String page){h.go(page);}
    void hint(String s){h.hint(s);}
    void section(String s){h.section(s);}
    void refresh(){h.redraw();}
    int n(String k){return t.n(k);}
    String name(String id){return id.startsWith("#")?p.getString("groupName:"+id,"Shared timer"):h.label(id);}
    String label(int min){return min==0?"Off":min+" min";}
    String clock(int min){return String.format(Locale.US,"%02d:%02d",min/60,min%60);}
    String left(long ms){return ms==0?"Time’s up":ms==Long.MAX_VALUE?"No limit":h.duration(ms)+" left";}
    String remaining(String pkg){
        Policy.Gate g=t.gate(pkg);
        if(g.reason==Policy.PAUSED)return "Paused";
        if(g.blocked())return "Time’s up";
        if(g.reason==Policy.CLEAR){
            int cap=n("launchCap:"+pkg);
            if(cap>0)return Math.max(0,cap-t.policy(pkg,ZonedDateTime.now()).launches)+" opens left";
            return n("days:"+pkg)!=0?"Scheduled":n("cool:"+pkg)>0?"Ready":"No limit";
        }
        if(p.getBoolean("progress",false) && g.reason==Policy.DAY){
            long max=t.daily(pkg,t.today())*Policy.MIN+t.state(pkg).extra;
            if(max>0)return Math.max(0,100-g.left*100/max)+"% used";
        }
        return left(g.left);
    }
    void show(String page,String id){
        switch(page){
            case "App timers":timers();break;
            case "Timer":timer(id);break;
            case "Time":expired(id);break;
            case "Digital wellbeing":settings();break;
            case "Shared timers":groups();break;
            case "Shared timer":group(id);break;
            case "Block schedule":schedule(id);break;
            case "Daily schedule":daily(id);break;
            case "Ignore settings":ignoreSettings();break;
            case "Ignore history":dashboard(false);break;
            case "Screen time":dashboard(true);break;
        }
    }
    void settings(){
        link("App timers",()->go("App timers"));
        link("Shared timers",()->go("Shared timers"));
        link("Ignore settings",()->go("Ignore settings"));
        link("Ignore history",()->go("Ignore history"));
        link("Screen time",()->go("Screen time"));
        section("Privacy");
        hint("Screen time and Ignore history are optional. When enabled, daily totals stay on this phone for up to 31 days of recorded use.");
        h.service();
    }
    ArrayList<String> ids(boolean groups){
        ArrayList<String> list=new ArrayList<>();
        for(String k:p.getAll().keySet())if(k.startsWith("limit:") && k.substring(6).startsWith("#")==groups)list.add(k.substring(6));
        list.sort((a,b)->name(a).compareToIgnoreCase(name(b)));
        return list;
    }
    void timers(){
        h.service();
        if(t.allPaused())hint("All limits are paused until the daily reset.");
        section("Individual limits");
        ArrayList<String> keys=ids(false);
        if(keys.isEmpty())hint("Hold an app name or choose Add timer to get started.");
        for(String pkg:keys)row(name(pkg),remaining(pkg),()->h.go("Timer",pkg));
        link("Add timer",()->go("Add timer"));
        row("Shared timers",""+ids(true).size(),()->go("Shared timers"));
        section("Manage");
        link("Set daily limits in bulk",()->select(null));
        if(!keys.isEmpty()||!ids(true).isEmpty()){
            link(t.allPaused()?"Resume all timers":"Pause all for today",()->{
                p.edit().putLong("allPause",t.allPaused()?-1:t.today()).apply();refresh();
            });
            link("Delete all timers",()->h.confirm("Delete all timers?",
                "Remove every individual limit, group and schedule. Saved history and home settings stay unchanged.",
                "Delete all",()->h.guard.deletion(()->{t.clearAll();refresh();})));
        }
        section("Preferences");
        link("Ignore settings",()->go("Ignore settings"));
        link("Ignore history",()->go("Ignore history"));
        h.choice("Time warning","warn",new String[]{"Off","1 minute","5 minutes","10 minutes","15 minutes"},1);
        if(h.num("warn",1)!=0){
            boolean notify=h.on("notify",false) && h.getSystemService(NotificationManager.class).areNotificationsEnabled();
            row("Android notifications",notify?"On":"Off",()->{
                if(!notify && android.os.Build.VERSION.SDK_INT>=33 &&
                        h.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                    h.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},303);
                }else if(!notify && !h.getSystemService(NotificationManager.class).areNotificationsEnabled()){
                    h.external(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,h.getPackageName()));
                }else{
                    p.edit().putBoolean("notify",!notify).apply();refresh();
                }
            });
            hint("With notifications off, Still shows a brief on-screen warning.");
        }
        h.toggle("Show time left","indicators",false);
        if(h.on("indicators",false))h.toggle("Daily progress as %","progress",false);
        row("Expiry message",p.getString("expiry","Time’s up."),()->h.input("Message · clear to reset",
            p.getString("expiry",""),false,s->{p.edit().putString("expiry",s.isEmpty()?null:s).apply();refresh();return true;}));
        String[] hours=new String[24];
        for(int i=0;i<24;i++)hours[i]=clock(i*60);
        h.choice("Daily reset","reset",hours,0);
        hint("Weekly limits reset on Monday at this hour. Changing the hour may start a new day.");
    }
    interface NumberAction {void set(int value);}
    void number(String title,int initial,int low,int high,NumberAction done){
        EditText v=new EditText(h);
        v.setInputType(InputType.TYPE_CLASS_NUMBER);
        v.setText(Integer.toString(initial));v.selectAll();v.setTextColor(h.fg);
        v.setPadding(h.dp(24),h.dp(16),h.dp(24),h.dp(16));
        AlertDialog d=new AlertDialog.Builder(h,h.dialogStyle).setTitle(title).setView(v)
            .setMessage(low==0?"Enter 0 to turn this off.":"Choose a value from "+low+" to "+high+".")
            .setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        h.modal=d;d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(q->{
            int value=-1;
            try{value=Integer.parseInt(v.getText().toString().trim());}catch(NumberFormatException ignored){}
            if(value<low || value>high){v.setError("Enter "+low+" to "+high);return;}
            d.dismiss();done.set(value);
        });
        v.requestFocus();d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    }
    void editLimit(String id){
        int old=t.limit(id);
        number("Daily minutes",old>0?old:30,id.startsWith("#")?1:0,1440,v->{t.set(id,v);refresh();});
    }
    void rule(String id,String key,String title,int high){
        int old=n(key+":"+id);
        boolean opens=key.equals("launchCap");
        row(title,opens?(old==0?"Off":""+old):label(old),()->number(title+(opens?"":" · minutes"),
            old,0,high,v->{
                t.option(id,key,v);
                if(key.equals("session") && v>0 && n("cool:"+id)==0)t.option(id,"cool",5);
                refresh();
            }));
    }
    void timer(String id){
        if(t.exempt.contains(id)){hint("This app stays available.");return;}
        Policy a=t.policy(id,ZonedDateTime.now());
        String g=t.group(id);
        section("Today");
        h.text(t.timed(id)?remaining(id):"No limit",26,h.fg);
        hint(h.duration(a.used)+" used · "+a.launches+" opens"+(a.pass>0?" · "+h.duration(a.pass)+" extension":""));
        if(!g.isEmpty())row("Shared timer",name(g),()->h.go("Shared timer",g));
        row("Daily limit",label(t.limit(id)),()->editLimit(id));
        row("Daily schedule",a.daily==t.limit(id)?"Customise":label(a.daily)+" today",()->h.go("Daily schedule",id));
        rule(id,"weekly","Weekly limit",10080);
        if(a.weekly>0)hint(h.duration(a.weekUsed)+" used this week.");
        section("Visits");
        rule(id,"session","Session limit",1440);
        rule(id,"cool","Cooldown",1440);
        hint("A session ends when you leave the app. A cooldown starts after each visit. Setting a session limit adds a 5-minute cooldown if none is set. You can change or disable it.");
        rule(id,"launchCap","Daily opens",1440);
        row("Block schedule",n("days:"+id)==0?"Off":"On",()->h.go("Block schedule",id));
        if(t.timed(id)){
            section("Manage");
            pause(id);
            if(t.personal(id))link("Delete timer",()->h.confirm("Delete timer?",
                "Remove individual limits and schedules for "+name(id)+"."+(g.isEmpty()?"":" Its shared timer will still apply."),
                "Delete",()->h.guard.deletion(()->{t.remove(id);exitTimer();})));
        }
    }
    void pause(String id){
        link(t.state(id).paused?"Resume timer":"Pause for today",()->{
            Budget b=t.state(id);b.paused=!b.paused;t.save(id,b);refresh();
        });
    }
    void exitTimer(){
        while(h.stack.size()>1 && (h.is("Timer")||h.is("Time")||h.is("Shared timer")))h.stack.remove(h.stack.size()-1);
        h.render();
    }
    void daily(String id){
        hint(name(id)+" · Choose a different daily allowance for each day. Other rules still apply.");
        for(int i=0;i<7;i++){
            final int day=i;
            String key="dow"+day;
            int old=p.getInt(key+":"+id,-1);
            row(DAYS[i],old<0?"Default":label(old),()->h.menu(DAYS[day],
                new String[]{"Use default","No daily limit","Custom minutes"},old<0?0:old==0?1:2,j->{
                    if(j==2)number("Minutes",old>0?old:30,1,1440,v->{t.option(id,key,v);refresh();});
                    else{t.option(id,key,j==0?-1:0);refresh();}
                }));
        }
    }
    void time(String id,String key,int value){
        TimePickerDialog d=new TimePickerDialog(h,h.dialogStyle,(picker,hour,min)->{
            int v=hour*60+min;
            int other=key.equals("start")?p.getInt("end:"+id,420):p.getInt("start:"+id,1320);
            if(v==other){h.say("Choose different start and end times.");return;}
            t.option(id,key,v);refresh();
        },value/60,value%60,true);
        h.modal=d;d.show();
    }
    void schedule(String id){
        hint(name(id)+" · Select the days a block starts. An end before the start carries over to the next morning.");
        int start=p.getInt("start:"+id,22*60),end=p.getInt("end:"+id,7*60);
        row("From",clock(start),()->time(id,"start",start));
        row("Until",clock(end),()->time(id,"end",end));
        int mask=n("days:"+id);
        section(mask==0?"Off · choose days":"Active days");
        for(int i=0;i<7;i++){
            int bit=1<<i;
            row(DAYS[i],(mask&bit)==0?"Off":"On",()->{
                if(start==end){h.say("Choose different times.");return;}
                p.edit().putInt("start:"+id,start).putInt("end:"+id,end).apply();
                t.option(id,"days",mask^bit);refresh();
            });
        }
        if(mask!=0)link("Disable schedule",()->{t.option(id,"days",0);refresh();});
    }

    void groups(){
        hint("Share one daily allowance across apps. Each app can join one group and keep its own limits.");
        for(String id:ids(true))row(name(id),left(t.state(id).remaining(t.limit(id))),()->h.go("Shared timer",id));
        link("New shared timer",()->h.input("Group name","",false,s->{
            if(s.isEmpty()){h.say("Enter a group name.");return false;}
            String id="#"+UUID.randomUUID();
            number("Shared minutes per day",45,1,1440,v->{
                p.edit().putString("groupName:"+id,s).apply();t.set(id,v);h.go("Shared timer",id);
            });
            return true;
        }));
    }
    void group(String id){
        if(!t.personal(id)){hint("This group has been removed.");return;}
        Budget b=t.state(id);
        h.text(name(id),24,h.fg);hint(h.duration(b.used)+" used · "+left(b.remaining(t.limit(id))));
        row("Shared daily limit",label(t.limit(id)),()->editLimit(id));
        link("Rename group",()->h.input("Group name",name(id),false,s->{
            if(!s.isEmpty())p.edit().putString("groupName:"+id,s).apply();
            refresh();return true;
        }));
        section("Members");
        ArrayList<String> members=new ArrayList<>();
        for(String k:p.getAll().keySet())if(k.startsWith("group:") && id.equals(t.group(k.substring(6))))members.add(name(k.substring(6)));
        Collections.sort(members);
        hint(members.isEmpty()?"No apps selected yet.":android.text.TextUtils.join("\n",members));
        link("Choose apps",()->select(id));
        pause(id);
        link("Delete shared timer",()->h.confirm("Delete "+name(id)+"?","Individual limits stay in place.","Delete",()->h.guard.deletion(()->{
            t.remove(id);exitTimer();
        })));
    }
    void select(String group){
        ArrayList<String> ids=new ArrayList<>(),labels=new ArrayList<>();
        for(Home.Entry a:h.apps)if(!t.exempt.contains(a.pkg)){
            String previous=t.group(a.pkg);
            if(group!=null && !previous.isEmpty() && !group.equals(previous))continue;
            ids.add(a.pkg);labels.add(a.name);
        }
        if(ids.isEmpty()){h.say("No available apps");return;}
        boolean[] selected=new boolean[ids.size()];
        for(int i=0;i<ids.size();i++)selected[i]=group!=null && group.equals(t.group(ids.get(i)));
        AlertDialog d=new AlertDialog.Builder(h,h.dialogStyle)
            .setTitle(group==null?"Set individual daily limits":"Apps in "+name(group))
            .setMultiChoiceItems(labels.toArray(new String[0]),selected,(dialog,i,on)->selected[i]=on)
            .setNegativeButton("Cancel",null).setPositiveButton(group==null?"Next":"Save",(dialog,w)->{
                if(group!=null){
                    SharedPreferences.Editor e=p.edit();
                    for(int i=0;i<ids.size();i++){
                        String pkg=ids.get(i);
                        if(selected[i])e.putString("group:"+pkg,group);
                        else if(group.equals(t.group(pkg)))t.detach(e,pkg);
                    }
                    e.apply();refresh();
                }else{
                    ArrayList<String> batch=new ArrayList<>();
                    for(int i=0;i<ids.size();i++)if(selected[i])batch.add(ids.get(i));
                    if(batch.isEmpty()){h.say("Select one or more apps.");return;}
                    number("Daily minutes for "+batch.size()+" apps",30,1,1440,value->{
                        for(String pkg:batch)t.set(pkg,value);
                        refresh();
                    });
                }
            }).create();
        h.modal=d;d.show();
    }
    void ignoreSettings(){
        h.choice("Ignore delay","delay",new String[]{"None","5 seconds","10 seconds","30 seconds"},0);
        h.toggle("Progressive delay","progressive",false);
        if(h.on("progressive",false))hint("Overrides the fixed delay. Wait 5, 15, 30, 60, then 120 seconds on successive extensions.");
        section("Per app, per day");
        for(String k:new String[]{"maxCount","maxMinutes"}){
            String title=k.equals("maxCount")?"Maximum ignores":"Extra minutes";
            row(title,n(k)==0?"Unlimited":""+n(k),()->number(title,n(k),0,1440,v->{h.put(k,v);refresh();}));
        }
        if(n("maxMinutes")==0)h.toggle("Allow Ignore for today","allDay",true);
        else hint("Ignore for today is unavailable while an extra-minute cap is set.");
        String phrase=p.getString("phrase","");
        row("Type to confirm",phrase.isEmpty()?"Off":"On",()->h.input("Phrase · clear to turn off",phrase,false,s->{
            p.edit().putString("phrase",s).apply();refresh();return true;
        }));
        hint("Only confirmed extensions count. Daily caps work independently of saved history. A shared limit can be ignored for one app at a time.");
        link("Ignore history",()->go("Ignore history"));
    }
    String reason(String pkg,int why){
        switch(why){
            case Policy.DAY:return "Daily limit reached";
            case Policy.WEEK:return "Weekly limit reached";
            case Policy.SESSION:return "Session complete";
            case Policy.COOLDOWN:return "Cooldown · "+h.duration(Math.max(0,t.l("until:"+pkg)-System.currentTimeMillis()))+" left";
            case Policy.GROUP:return name(t.group(pkg))+" · shared limit reached";
            case Policy.LAUNCH:return "Daily opening limit reached";
            case Policy.SCHEDULE:return "Scheduled block until "+clock(n("end:"+pkg));
            default:return "Limit reached";
        }
    }
    void expired(String id){
        Policy.Gate gate=t.gate(id);
        if(!gate.blocked()){h.root();return;}
        t.hit(id);
        h.flex();h.title(p.getString("expiry","Time’s up."));
        h.text(name(id),24,h.fg);h.space(8);
        hint(reason(id,gate.reason)+"\n"+h.duration(t.state(id).used)+" used today");
        if(h.on("history",false)&&t.count(id)>0)hint("Ignored "+t.count(id)+" times today");
        h.space(24);
        TextView home=h.text("Go home",22,h.accent);home.setMinHeight(h.dp(60));h.action(home,h::root);
        if(t.allow(id,1)||t.allow(id,0)){
            TextView ignore=h.text("Ignore",16,h.dim);ignore.setMinHeight(h.dp(48));
            h.guard.hold(ignore,()->{
                int fixed=new int[]{0,5,10,30}[n("delay")];
                int delay=Policy.delay(t.count(id),fixed,h.on("progressive",false));
                if(delay==0){ignoreMenu(id);return;}
                ignore.setEnabled(false);
                h.waiting=new CountDownTimer(delay*1000L,500){
                    public void onTick(long ms){ignore.setText("Ignore in "+((ms+999)/1000)+"s");}
                    public void onFinish(){
                        ignore.setEnabled(true);ignore.setText("Ignore");
                        if(h.active && ignore.isAttachedToWindow() && h.is("Time"))ignoreMenu(id);
                    }
                }.start();
            });
        }else hint("No more extensions today.");
        h.flex();
        if(h.on("emergency",false)||h.guard.strict())link("Emergency access",()->h.confirm("Open for five minutes?",
            "This overrides the current limit and counts towards usage.","Open",()->{t.emergency(id);h.open(h.find(id));}));
        TextView manage=h.text("Manage timer",14,h.dim);manage.setMinHeight(h.dp(48));
        h.action(manage,()->h.go("Timer",id));
    }
    void ignoreMenu(String id){
        ArrayList<Integer> values=new ArrayList<>();
        ArrayList<String> names=new ArrayList<>();
        for(int v:new int[]{5,10,15,-1,0})if(t.allow(id,v<0?1:v)){
            values.add(v);names.add(v<0?"Custom duration":v==0?"For today":v+" minutes");
        }
        if(names.isEmpty()){refresh();return;}
        h.menu("Ignore",names.toArray(new String[0]),-1,index->{
            int v=values.get(index);
            if(v<0){
                int max=n("maxMinutes")==0?1440:n("maxMinutes")-t.granted(id);
                if(max>0)number("Extra minutes",Math.min(20,max),1,max,m->confirmGrant(id,m));
            }else confirmGrant(id,v);
        });
    }
    void confirmGrant(String id,int value){
        String phrase=p.getString("phrase","");
        if(phrase.isEmpty()){grant(id,value);return;}
        EditText edit=new EditText(h);edit.setSingleLine(true);edit.setTextColor(h.fg);
        edit.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        AlertDialog d=new AlertDialog.Builder(h,h.dialogStyle).setTitle("Type to confirm").setMessage(phrase)
            .setView(edit).setNegativeButton("Cancel",null).setPositiveButton("Ignore",null).create();
        h.modal=d;d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!edit.getText().toString().trim().equals(phrase)){edit.setError("Enter the phrase shown above.");return;}
            d.dismiss();grant(id,value);
        });
    }
    void grant(String pkg,int minutes){
        if(t.blocked(pkg)&&!t.grant(pkg,minutes)){refresh();return;}
        h.open(h.find(pkg));
    }

    void dashboard(boolean screen){
        String key=screen?"stats":"history";
        boolean enabled=h.on(key,false);
        String title=screen?"Track screen time":"Save Ignore history";
        row(title,enabled?"On":"Off",()->{
            if(enabled){p.edit().putBoolean(key,false).apply();refresh();}
            else h.confirm(title+"?",screen?
                "With timer access enabled, Still records daily foreground time for launcher apps and unlock counts on this phone. System apps excluded from timers are skipped. No screen contents are read.":
                "Still saves daily totals for timed apps, including use, limits reached, confirmed ignores and extra time on this phone.",
                "Enable",()->{p.edit().putBoolean(key,true).apply();refresh();});
        });
        if(!enabled)hint("Tracking is off. Any previously saved totals remain available until cleared.");
        else{
            if(!TimerService.running)h.service();
            hint(screen?"Estimates start when tracking is enabled. Unlocks count Android user-present events.":"Time used during a timed extension is shown separately. All-day overrides count as an Ignore.");
        }
        String periodKey=screen?"screenPeriod":"historyPeriod";
        h.choice("Period",periodKey,new String[]{"Today","This week","This month"},0);
        long end=t.today();
        long start=n(periodKey)==0?end:n(periodKey)==1?Policy.monday(end):LocalDate.ofEpochDay(end).withDayOfMonth(1).toEpochDay();
        Map<String,Journal.Totals> map=t.journal.read(start,end);
        ArrayList<String> ids=new ArrayList<>();
        long total=0,extra=0,count=0,hits=0;
        for(Map.Entry<String,Journal.Totals> entry:map.entrySet()){
            Journal.Totals v=entry.getValue();
            if(screen?v.screen>0:(v.usage+v.count+v.hits)>0)ids.add(entry.getKey());
            total+=screen?v.screen:v.usage;extra+=v.extra;count+=v.count;hits+=v.hits;
        }
        ids.sort((a,b)->Long.compare(screen?map.get(b).screen:map.get(b).count,screen?map.get(a).screen:map.get(a).count));
        section(screen?"Active app time":"Timed app usage");
        h.text(h.duration(total),32,h.fg);
        if(screen)hint(map.getOrDefault("",new Journal.Totals()).unlocks+" unlocks");
        else hint(count+" ignores · "+h.duration(extra)+" extra used\n"+hits+" limits reached · once per app per day");
        if(ids.isEmpty())hint("No recorded apps for this period.");
        for(String id:ids){
            Journal.Totals v=map.get(id);
            if(screen)row(name(id),h.duration(v.screen),()->h.go("App",id));
            else{
                row(name(id),v.count+" ignores",()->h.go("Timer",id));
                hint(h.duration(v.usage)+" used · "+h.duration(v.extra)+" extra used · "+v.granted+" min granted");
            }
        }
        h.space(20);
        link(screen?"Clear screen time":"Clear Ignore history",()->h.confirm("Clear saved totals?",
            "This removes all periods from this dashboard. Active limits and daily Ignore caps stay in place.",
            "Clear",()->{t.journal.clear(screen);refresh();}));
    }
}
