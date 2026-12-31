package in.stillhome.launcher;

import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;

final class Design {
    final Home h;
    final SharedPreferences p;
    static final String[] PARTS={"Clock","Date","Apps","Battery"};
    static final String[] SIZE={"clockSize","dateSize","size","batterySize"};
    static final int[] DEFAULT={72,17,23,14}, LOW={24,12,14,10},HIGH={112,30,38,28};
    static final String[] STYLES={"Classic","Wide","Dotted","Stacked","Seconds"};
    static final String[] VISIBLE={"clock","date","showFav","battery"};
    static final int[] PALETTE={0xff000000,0xff202124,0xff545958,0xfff4efe4,0xffffffff,0xffbacdbb,0xff9abada,0xffdda990};
    static final String[] RESET={"theme","font","align","size","bold","margin","space","clockSize","dateSize",
            "batterySize","letters","canvas","clockStyle","pos","fade"};
    static final String[] FIELDS={"font","bold","align","pos","opacity","colour","letters","file"};
    final Map<String,Typeface> cache=new HashMap<>();
    Preview preview;
    int part;
    boolean drawing;
    Design(Home home){h=home;p=h.p;}
    void reset(){
        SharedPreferences.Editor edit=p.edit();
        for(String key:p.getAll().keySet())if(Options.style(key))edit.remove(key);
        for(int i=0;i<PARTS.length;i++)for(String key:FIELDS)edit.remove(key+i);
        edit.apply();
    }
    int position(int i){return i==2?h.num("pos",2):h.num("pos"+i,i==3?2:0);}
    int gravity(int i){
        return new int[]{Gravity.LEFT,Gravity.CENTER_HORIZONTAL,Gravity.RIGHT}[h.num("align"+i,h.num("hand",0)==0?h.num("align",0):h.num("hand",0)==1?0:2)];
    }
    int colour(int i){if(h.on("hc",false))return Scene.ink(background());return h.num("colour"+i,i==0 || i==2?h.fg:h.dim);}
    int background(){return h.num("canvas",h.bg);}
    static boolean light(int c){
        return Color.red(c)*299+Color.green(c)*587+Color.blue(c)*114>=155000;
    }
    Typeface face(int i){
        String file=p.getString("file"+i,"");
        Typeface face=null;
        if(!file.isEmpty()){
            face=cache.get(file);
            if(face==null){
                try{
                    face=new Typeface.Builder(Transfer.font(h,file)).build();
                    if(face!=null)cache.put(file,face);
                }catch(RuntimeException ignored){}
            }
        }
        if(face==null)face=Typeface.create(new String[]{"sans-serif","serif","monospace","sans-serif-light"}[
                h.num("font"+i,h.num("font",0))],Typeface.NORMAL);
        int weight=h.num("weight"+i,0);
        if(weight!=0 && android.os.Build.VERSION.SDK_INT>=28)return Typeface.create(face,weight*100,false);
        return h.on("bold"+i,h.on("bold",false))?Typeface.create(face,Typeface.BOLD):face;
    }
    void style(TextView v,int i){
        v.setTypeface(face(i));v.setTextColor(colour(i));
        v.setGravity(Gravity.CENTER_VERTICAL|gravity(i));
        v.setLetterSpacing(h.num("letters"+i,i==2?h.num("letters",0):0)/100f);
        v.setAlpha(h.on("hc",false)?1f:h.num("opacity"+i,100)/100f);
        if(i!=2)h.extras.placement(v,i);
    }
    String format(){
        boolean full=h.on("24",true);
        String prefix=full?"HH":"h",suffix=full?"":" a";
        int mode=h.num("clockStyle",0);
        String sep=new String[]{":","   ",".","\n",":"}[mode];
        return prefix+sep+"mm"+(mode==4?":ss":"")+suffix;
    }
    void populate(){
        if(h.num("mode",0)==1)return;
        for(int zone=0;zone<3;zone++){
            if(zone>0)h.flex();
            for(int i=0;i<4;i++){
                if(position(i)!=zone || !h.on(VISIBLE[i],i!=3))continue;
                if(i==0)h.clock(format(),h.num("clockSize",72),0,()->h.gesture(4));
                if(i==1)h.clock(Home.days[h.num("format",0)],h.num("dateSize",17),1,()->h.gesture(5));
                if(i==2){
                    if(!h.fav.isEmpty())h.space(18);
                    for(String id:h.fav){
                        Home.Entry a=h.find(id);
                        if(a!=null && !h.on("hide:"+id,false))h.favourite(a);
                    }
                }
                if(i==3){
                    h.space(16);h.batteryText=h.text("",h.num("batterySize",14),h.dim);
                    style(h.batteryText,3);h.updateBattery();
                }
            }
            if(zone==2 && !drawing)h.music.attach();
        }
    }
    // The preview measures the real home layout in screen pixels, then scales it to fit.
    final class Preview extends FrameLayout {
        View content;
        Preview(){
            super(h);
            setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            setBackgroundColor(h.walls.s.system()?Color.TRANSPARENT:h.bg);
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent event){return true;}
        @Override public boolean onTouchEvent(MotionEvent event){return h.walls.touch(event);}
        void repaint(){
            removeAllViews();
            LinearLayout old=h.box;
            TextView battery=h.batteryText;
            int fg=h.fg,dim=h.dim;
            try{
                drawing=true;
                h.box=h.col();content=h.box;
                int margin=h.dp(h.num("margin",30));
                content.setPadding(margin,h.dp(48),margin,h.dp(36));
                if(!h.walls.enabled())content.setBackgroundColor(background());
                if(p.contains("canvas")){
                    boolean pale=light(background());h.fg=pale?0xff20221f:0xfff2f2ef;h.dim=pale?0xff60645f:0xffa1a5a4;
                }
                populate();
                if(h.walls.enabled())content=new Stage(h,h.box,true);
            }finally{
                h.box=old;h.batteryText=battery;h.fg=fg;h.dim=dim;drawing=false;
            }
            addView(content);
            content.setPivotX(0);content.setPivotY(0);
            requestLayout();
        }
        @Override protected void onMeasure(int ws,int hs){
            int width=MeasureSpec.getSize(ws),height=MeasureSpec.getSize(hs);
            setMeasuredDimension(width,height);
            if(content==null)return;
            View screen=h.getWindow().getDecorView();
            int w=Math.max(1,screen.getWidth()),v=Math.max(1,screen.getHeight());
            WindowInsets insets=screen.getRootWindowInsets();
            if(content instanceof Stage && insets!=null)HomeBars.inset(content,insets,((Stage)content).showStatus);
            content.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(v,MeasureSpec.EXACTLY));
            float scale=Math.min((width-h.dp(12))/(float)w,(height-h.dp(12))/(float)v);
            content.setScaleX(scale);content.setScaleY(scale);
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            if(content==null)return;
            int w=content.getMeasuredWidth(),height=content.getMeasuredHeight();
            float scale=content.getScaleX();
            int x=(int)((getWidth()-w*scale)/2),y=(int)((getHeight()-height*scale)/2);
            content.layout(x,y,x+w,y+height);
        }
        @Override protected void dispatchDraw(Canvas c){
            super.dispatchDraw(c);
            if(content==null)return;
            Paint edge=new Paint(Paint.ANTI_ALIAS_FLAG);
            edge.setStyle(Paint.Style.STROKE);edge.setStrokeWidth(h.dp(1));edge.setColor(h.small);
            c.drawRoundRect(content.getLeft(),content.getTop(),content.getLeft()+content.getWidth()*content.getScaleX(),
                content.getTop()+content.getHeight()*content.getScaleY(),h.dp(2),h.dp(2),edge);
        }
    }
    final Runnable redrawPreview=()->{if(preview!=null)preview.repaint();};
    void update(){
        if(preview!=null){preview.removeCallbacks(redrawPreview);preview.postOnAnimation(redrawPreview);}
    }
    void editor(){
        boolean wall=h.is("Wallpaper");
        LinearLayout all=h.col();if(!h.walls.s.system())all.setBackgroundColor(h.bg);
        LinearLayout nav=new LinearLayout(h);nav.setBackgroundColor(h.bg);
        TextView back=new TextView(h);h.ink(back,"Back",16,h.dim);back.setPadding(h.dp(20),0,h.dp(12),0);
        h.action(back,h::onBackPressed);nav.addView(back,new LinearLayout.LayoutParams(-2,h.dp(48)));
        TextView now=new TextView(h);h.ink(now,wall?"Wallpaper":"Live preview",18,h.fg);now.setGravity(Gravity.CENTER);
        nav.addView(now,new LinearLayout.LayoutParams(0,h.dp(48),1));
        TextView done=new TextView(h);h.ink(done,"Home",16,h.accent);done.setPadding(h.dp(12),0,h.dp(20),0);
        h.action(done,h::root);nav.addView(done,new LinearLayout.LayoutParams(-2,h.dp(48)));
        all.addView(nav);
        boolean wide=h.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout body=h.col();if(wide)body.setOrientation(LinearLayout.HORIZONTAL);
        all.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        preview=new Preview();
        body.addView(preview,new LinearLayout.LayoutParams(wide?0:-1,wide?-1:0,wide?.38f:.42f));
        LinearLayout panel=h.col();panel.setBackgroundColor(h.bg);body.addView(panel,new LinearLayout.LayoutParams(wide?0:-1,wide?-1:0,wide?.62f:.58f));
        LinearLayout tabs=new LinearLayout(h);
        String[] names=wall?Walls.TABS:PARTS;
        int current=wall?h.walls.tab:part;
        for(int i=0;i<names.length;i++){
            final int idx=i;
            TextView v=new TextView(h);h.ink(v,names[i],wall?14:15,current==i?h.accent:h.dim);
            v.setGravity(Gravity.CENTER);v.setSelected(current==i);
            if(current==i)v.setTypeface(v.getTypeface(),Typeface.BOLD);
            h.action(v,()->{if(wall){h.walls.tracing=false;h.walls.tab=idx;}else part=idx;h.route().scroll=0;h.render();});
            tabs.addView(v,new LinearLayout.LayoutParams(0,h.dp(48),1));
        }
        panel.addView(tabs);
        panel.addView(h.scroll,new LinearLayout.LayoutParams(-1,0,1));
        h.setContentView(all);
        h.box.setPadding(h.dp(24),0,h.dp(24),h.dp(32));
        preview.repaint();
        if(wall){
            h.walls.controls();
            ScrollView panelScroll=h.scroll;int top=h.route().scroll;
            if(top>0)panelScroll.post(()->panelScroll.scrollTo(0,top));
            return;
        }
        if(h.num("mode",0)==1)h.link("Leave Blank mode to preview",()->{h.put("mode",2);h.redraw();});
        if(part==2 && h.fav.isEmpty())h.link("Choose favourites",()->h.go("Favourites"));
        if(!h.on(VISIBLE[part],part!=3))h.link("Show "+PARTS[part].toLowerCase(Locale.ROOT),()->{
            p.edit().putBoolean(VISIBLE[part],true).putInt("mode",2).apply();h.redraw();
        });
        if(part==0){
            h.choice("Clock design","clockStyle",STYLES,0);
            h.toggle("24-hour clock","24",true);
        }
        if(part==1)h.choice("Date format","format",Home.days,0);
        fontPicker(part);
        h.toggle("Bold","bold"+part,h.on("bold",false));
        if(android.os.Build.VERSION.SDK_INT>=28)h.choice("Font weight","weight"+part,new String[]{"Use bold setting","100","200","300","400","500","600","700","800","900"},0);
        h.choice("Alignment","align"+part,Home.aligns,h.num("align",0));
        h.choice("Position",part==2?"pos":"pos"+part,Home.positions,part>=2?2:0);
        h.slider("Horizontal offset (dp)","offsetX"+part,-120,120,0,false);
        h.slider("Vertical offset (dp)","offsetY"+part,-180,180,0,false);
        h.slider("Size",SIZE[part],LOW[part],HIGH[part],DEFAULT[part],false);
        h.slider("Opacity (%)","opacity"+part,5,100,100,false);
        h.slider("Letter spacing","letters"+part,-4,14,part==2?h.num("letters",0):0,false);
        swatches("Text colour","colour"+part,colour(part));
        if(!h.walls.enabled())swatches("Solid background","canvas",background());
        h.link("Wallpaper",()->h.go("Wallpaper"));
        h.link("Reset "+PARTS[part].toLowerCase(Locale.ROOT)+" style",()->{
            SharedPreferences.Editor e=p.edit().remove(SIZE[part]);
            for(String field:FIELDS)e.remove(field+part);
            e.remove("weight"+part).remove("offsetX"+part).remove("offsetY"+part);
            if(part==2)e.remove("pos");
            if(part==0)e.remove("clockStyle");
            e.apply();h.redraw();
        });
        if(h.route().scroll>0){ScrollView s=h.scroll;int y=h.route().scroll;s.post(()->s.scrollTo(0,y));}
    }
    void swatches(String title,String key,int colour){
        String hex=String.format(Locale.ROOT,"#%06X",colour&0xffffff);
        h.row(title,hex,()->h.input("Hex colour · clear to reset",hex,false,s->{
            if(s.isEmpty())p.edit().remove(key).apply();
            else{
                if(!s.matches("#?[a-fA-F0-9]{6}"))return false;
                h.put(key,Color.parseColor(s.startsWith("#")?s:"#"+s));
            }
            h.redraw();return true;
        }));
        LinearLayout chips=new LinearLayout(h);
        for(int c:PALETTE){
            FrameLayout touch=new FrameLayout(h);
            View dot=new View(h);
            GradientDrawable disk=new GradientDrawable();
            disk.setShape(GradientDrawable.OVAL);disk.setColor(c);
            disk.setStroke(h.dp(colour==c?3:1),colour==c?h.accent:h.small);
            dot.setBackground(disk);
            touch.addView(dot,new FrameLayout.LayoutParams(h.dp(26),h.dp(26),Gravity.CENTER));
            touch.setContentDescription(String.format(Locale.ROOT,"%s #%06X",title,c&0xffffff));
            h.action(touch,()->{h.put(key,c);h.redraw();});
            chips.addView(touch,new LinearLayout.LayoutParams(0,h.dp(48),1));
        }
        h.add(chips);
    }
    List<String> fonts(){
        List<String> ids=new ArrayList<>();
        for(String k:p.getAll().keySet())if(k.startsWith("type."))ids.add(k.substring(5));
        ids.sort((a,b)->p.getString("type."+a,"").compareToIgnoreCase(p.getString("type."+b,"")));
        return ids;
    }
    void fontPicker(int i){
        List<String> ids=fonts();
        String id=p.getString("file"+i,"");
        int selected=ids.contains(id)?4+ids.indexOf(id):h.num("font"+i,h.num("font",0));
        List<String> labels=new ArrayList<>(Arrays.asList(Home.fonts));
        for(String token:ids)labels.add(p.getString("type."+token,"Imported"));
        labels.add("Import TTF or OTF…");
        h.row("Typeface",labels.get(selected),()->h.menu("Typeface",labels.toArray(new String[0]),selected,j->{
            if(j==labels.size()-1){h.transfer.chooseFont(i);return;}
            SharedPreferences.Editor e=p.edit().remove("file"+i);
            if(j<4)e.putInt("font"+i,j);
            else e.putString("file"+i,ids.get(j-4));
            e.apply();h.redraw();
        }));
    }
    void manageFonts(){
        h.link("Import TTF or OTF",()->h.transfer.chooseFont(-1));
        h.hint("Files are copied to Still. Choose a typeface for each element in Live preview.");
        for(String id:fonts()){
            String name=p.getString("type."+id,"Imported");
            h.row(name,"Remove",()->h.confirm("Remove "+name+"?","Elements using this font will fall back to a built-in typeface.","Remove",()->{
                SharedPreferences.Editor e=p.edit().remove("type."+id);
                for(int i=0;i<4;i++)if(p.getString("file"+i,"").equals(id))e.remove("file"+i);
                e.apply();cache.remove(id);Transfer.font(h,id).delete();h.redraw();
            }));
        }
    }
}