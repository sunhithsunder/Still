package in.stillhome.launcher;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import static in.stillhome.launcher.Scene.*;

final class Walls {
    static final String[] SOURCES={"Use appearance","System wallpaper","Solid colour","AMOLED black","Gradient","Choose photo…","Moonridge","Dunes","Evergreen"};
    static final String[] TABS={"Source","Frame","Tone","Text","FX"};
    static final int PICK=520;
    final Home h;
    Scene s;
    Stage stage;
    String cacheKey="",pending="";
    Bitmap cache;
    boolean tracing;
    TextView notice;
    int tab;
    float lastX,lastY,distance;
    Walls(Home home){h=home;}
    void setup(){
        if(stage!=null)stage.stop();
        stage=null;notice=null;
        if(!h.is("Wallpaper"))tracing=false;
        s=Scene.parse(h.p.getString("wall",""));
        Window w=h.getWindow();
        if(s.system()&&(h.is("Wallpaper")||h.is("Home")||h.is("Live preview"))){
            w.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }else w.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
    }
    boolean enabled(){return s.source()!=THEME;}
    void bind(Stage target){
        stage=target;
        if(s.source()<PHOTO){cache=null;cacheKey="";return;}
        final Scene requested=s;
        String id=s.source()+"-"+s.photo;
        if(id.equals(cacheKey)&&cache!=null){target.prepare(cache);return;}
        if(id.equals(pending))return;
        pending=id;
        h.loader.execute(()->{
            Bitmap b=null;
            try{b=Art.picture(h,requested);}catch(RuntimeException|OutOfMemoryError ignored){}
            final Bitmap result=b;
            h.handler.post(()->{
                if(h.isDestroyed()||!id.equals(pending))return;
                pending="";
                if(!id.equals(s.source()+"-"+s.photo))return;
                cache=result;cacheKey=id;
                if(stage!=null)stage.prepare(cache);
                if(result==null)h.say("Image unavailable. Choose another wallpaper.");
            });
        });
    }
    void cleanup(){
        Set<String> retain=new HashSet<>();
        for(Map.Entry<String,?> item:h.p.getAll().entrySet()){
            String key=item.getKey();
            if(key.equals("wall")||key.endsWith(".wall"))retain.add(Scene.parse((String)item.getValue()).photo);
        }
        File[] files=h.getFilesDir().listFiles();
        if(files!=null)for(File f:files)if(f.getName().startsWith("scene-")&&!retain.contains(f.getName().substring(6)))f.delete();
        if(cacheKey.startsWith(PHOTO+"-")&&!retain.contains(cacheKey.substring(2))){cache=null;cacheKey="";}
    }
    void pick(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try{h.startActivityForResult(i,PICK);}catch(ActivityNotFoundException e){h.say("Image picker unavailable");}
    }
    void result(int result,Intent data){
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null)return;
        String profile=h.profiles.viewed;
        h.loader.execute(()->{
            try{
                String id=Art.load(h,data.getData());
                h.handler.post(()->{
                    if(h.isDestroyed()||!profile.equals(h.profiles.store.active())||!h.is("Wallpaper")){
                        Art.path(h,id).delete();return;
                    }
                    select(PHOTO,id);
                });
            }catch(Exception|OutOfMemoryError error){h.transfer.ui(()->h.say("Choose a supported photo up to 48 MB"));}
        });
    }
    void select(int source,String id){
        if(source==PHOTO && id.isEmpty()){pick();return;}
        tracing=false;
        s=new Scene();s.v[SOURCE]=source;s.photo=id;
        if(source==SOLID)s.v[A]=h.design.background();
        save();cleanup();h.route().scroll=0;h.render();
    }
    void save(){
        SharedPreferences.Editor e=h.p.edit();
        if(enabled())e.putString("wall",s.encode());else e.remove("wall");
        e.apply();
    }
    void set(int k,int value){s.v[k]=value;save();h.redraw();}
    void choice(String label,int k,String... entries){
        h.row(label,entries[s.v[k]],()->h.menu(label,entries,s.v[k],i->set(k,i)));
    }
    void toggle(String title,int key){h.row(title,s.v[key]==0?"Off":"On",()->set(key,1-s.v[key]));}
    void slider(String label,int key,int lo,int hi){
        TextView title=h.text(label+"   "+s.v[key],16,h.fg);title.setMinHeight(h.dp(36));
        SeekBar bar=new SeekBar(h);bar.setMax(hi-lo);bar.setProgress(s.v[key]-lo);
        bar.setMinimumHeight(h.dp(48));bar.setContentDescription(label);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){save();}
            public void onProgressChanged(SeekBar b,int p,boolean user){
                if(!user)return;
                s.v[key]=lo+p;title.setText(label+"   "+(lo+p));
                if(stage!=null){stage.dirty=true;stage.postInvalidateOnAnimation();}
                if(!b.isPressed())save();
            }
        });h.add(bar);
    }
    void colour(String title,int k){
        String hex=String.format(Locale.ROOT,"#%06X",s.v[k]&0xffffff);
        h.row(title,hex,()->h.input("Six-digit hex colour",hex,false,value->{
            if(!value.matches("#?[a-fA-F0-9]{6}"))return false;
            set(k,Color.parseColor(value.startsWith("#")?value:"#"+value));return true;
        }));
        LinearLayout row=new LinearLayout(h);
        for(int c:Design.PALETTE){
            TextView dot=new TextView(h);dot.setText("●");dot.setTextSize(27);dot.setTextColor(c);dot.setGravity(Gravity.CENTER);
            dot.setShadowLayer(3,0,0,h.dim);dot.setContentDescription(String.format(Locale.ROOT,"%s #%06X",title,c&0xffffff));
            h.action(dot,()->set(k,c));row.addView(dot,new LinearLayout.LayoutParams(0,h.dp(48),1));
        }
        h.add(row);
    }
    void warning(boolean low){
        TextView view=notice;
        if(view!=null && low!=(view.getVisibility()==View.VISIBLE))
            view.post(()->{if(notice==view)view.setVisibility(low?View.VISIBLE:View.GONE);});
    }
    void controls(){
        int src=s.source();
        boolean image=src>=PHOTO;
        notice=h.text("Low contrast · adjust the text or background",14,h.accent);notice.setVisibility(View.GONE);
        if(tab==0){
            h.hint("Wallpaper for "+h.profiles.store.name(h.profiles.store.active())+". Changes save as you go.");
            h.row("Source",src==PHOTO?"Photo":SOURCES[src],()->h.menu("Wallpaper source",SOURCES,src,i->select(i,"")));
            if(src==SOLID||src==GRADIENT)colour(src==SOLID?"Colour":"Start colour",A);
            if(src==GRADIENT){colour("End colour",B);choice("Direction",AXIS,"Vertical","Horizontal","Diagonal");}
            if(src==SYSTEM)h.hint("Android draws your system wallpaper. The preview shows a window onto it. Use a photo to crop or filter an image.");
            if(src==PHOTO)h.link("Replace photo",this::pick);
            h.section("Collection");
            for(int i=6;i<SOURCES.length;i++){int n=i;h.row(SOURCES[i],src==i?"Selected":"",()->select(n,""));}
            if(enabled())h.link("Remove wallpaper",()->select(THEME,""));
            h.hint("Photos are copied into Still and excluded from backups. Replacing the last copy removes it from Still. Originals stay in your gallery.");
            return;
        }
        if(!enabled()){h.hint("Choose a wallpaper in Source first.");return;}
        if(tab==1){
            if(!image){h.hint("Choose a photo or a landscape to adjust framing.");return;}
            int pos=s.pose(h.getResources().getConfiguration().orientation==2);
            h.hint((pos==PORTRAIT?"Portrait":"Landscape")+" · rotate to edit the other orientation. Pinch to zoom and drag to move.");
            toggle("Lock position",LOCK);
            if(s.v[LOCK]==0){
                choice("Scale",pos,"Fill","Fit","Centre");
                slider("Zoom (%)",pos+1,50,400);slider("Horizontal",pos+2,-100,100);slider("Vertical",pos+3,-100,100);
                toggle("Flip horizontally",FLIP);
                h.link("Reset this orientation",()->{System.arraycopy(DEFAULT,pos,s.v,pos,4);save();h.redraw();});
            }
        }else if(tab==2){
            if(image)slider("Blur",BLUR,0,100);
            if(!s.system()){
                slider("Brightness",BRIGHT,0,100);slider("Saturation",SAT,0,100);
                slider("Contrast",CONTRAST,0,200);slider("Grayscale",GRAY,0,100);slider("Cool to warm",TEMP,-100,100);
            }
            slider("Dark overlay",DIM,0,100);slider("Vignette",VIGNETTE,0,100);slider("Film grain",GRAIN,0,100);
            h.link("Reset tone",()->{System.arraycopy(DEFAULT,BLUR,s.v,BLUR,GRAIN-BLUR+1);save();h.redraw();});
        }else if(tab==3){
            toggle("Automatic text colour",AUTO);toggle("Text shadows",SHADOW);
            slider("Shade behind favourites",SHADE,0,100);
            if(image)toggle("Blur behind text",FROST);
            h.hint("Contrast is estimated at each label. System wallpaper uses Android’s primary colour when available. High contrast overrides manual text colours.");
        }else{
            if(s.system()){h.hint("Choose a photo or a landscape for effects.");return;}
            choice("Filter",FILTER,"Original","Duotone","Sepia","Faded film","Cool print");
            if(s.v[FILTER]==1){colour("Shadows",DUO_A);colour("Highlights",DUO_B);}
            if(image){
                slider("Pixelation",PIXEL,0,100);
                toggle("Tilt parallax",PARALLAX);
                h.hint("Uses the gravity sensor while Home is visible. Paused in battery saver.");
                h.section("Clock depth");
                h.hint("Trace around a foreground object in the preview. The outline closes automatically and covers the overlapping part of the clock.");
                h.link(tracing?"Finish outline":"Trace foreground",()->{tracing=!tracing;h.redraw();});
                if(!s.outline.isEmpty())h.link("Clear outline",()->{tracing=false;s.outline.clear();save();h.redraw();});
            }
        }
    }
    boolean touch(MotionEvent e){
        if(stage==null||stage.bitmap==null||!h.is("Wallpaper"))return true;
        int action=e.getActionMasked();
        float x=(e.getX()-stage.getLeft())/stage.getScaleX(),y=(e.getY()-stage.getTop())/stage.getScaleY();
        if(tracing && tab==4){
            if(action==MotionEvent.ACTION_DOWN)s.outline.clear();
            if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_MOVE)stage.trace(x,y);
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){save();tracing=false;h.redraw();}
            return true;
        }
        if(tab!=1||s.v[LOCK]!=0)return true;
        int pos=s.pose(stage.width>stage.height);
        if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_POINTER_UP)distance=0;
        if(action==MotionEvent.ACTION_MOVE && e.getPointerCount()>1){
            float d=(float)Math.hypot(e.getX(1)-e.getX(),e.getY(1)-e.getY());
            if(distance>1)s.v[pos+1]=clamp(Math.round(s.v[pos+1]*d/distance),50,400);
            distance=d;
        }else if(action==MotionEvent.ACTION_MOVE){
            s.v[pos+2]=clamp(s.v[pos+2]+Math.round((x-lastX)*200/Math.max(1,stage.width)),-100,100);
            s.v[pos+3]=clamp(s.v[pos+3]+Math.round((y-lastY)*200/Math.max(1,stage.height)),-100,100);
        }
        lastX=x;lastY=y;stage.invalidate();
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){save();h.redraw();}
        return true;
    }
}
