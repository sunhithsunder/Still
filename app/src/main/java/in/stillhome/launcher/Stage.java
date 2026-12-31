package in.stillhome.launcher;

import android.app.*;
import android.graphics.*;
import android.hardware.*;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.util.*;
import static in.stillhome.launcher.Scene.*;

final class Stage extends FrameLayout implements SensorEventListener {
    final Home h;
    final Walls owner;
    final Scene scene;
    final int[] v;
    final boolean preview,showStatus;
    boolean darkIcons,iconsSet;
    private final Runnable applyIcons=this::updateIcons;
    private void updateIcons(){
        if(isAttachedToWindow() && owner.stage==this && h.is("Home"))HomeBars.icons(h.getWindow(),darkIcons);
    }
    final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Matrix matrix=new Matrix(),inverse=new Matrix();
    final ArrayList<TextView> labels=new ArrayList<>();
    final Rect area=new Rect(),apps=new Rect(),clock=new Rect();
    final Path mask=new Path(),clip=new Path();
    final float[] point=new float[2];
    Bitmap bitmap,pixels,soft,processed;
    int lastBlur=-1,lastPixel=-1;
    float[] colour;
    int base,system=0xff303030;
    float tiltX,tiltY,x0,y0;
    boolean started,dirty=true;
    SensorManager sensors;
    LinearGradient gradient;
    RadialGradient edge;
    Shader grain;
    int width,height;
    Stage(Home home,View child,boolean small){
        super(home);
        h=home;preview=small;owner=h.walls;scene=owner.s;v=scene.v;
        showStatus=h.on("status",false);
        if(!preview)setOnApplyWindowInsetsListener((view,insets)->{
            HomeBars.inset(view,insets,showStatus);return insets;
        });
        addView(child,new LayoutParams(-1,-1));setWillNotDraw(false);
        if(scene.system() && Build.VERSION.SDK_INT>=27)try{
            WallpaperColors colours=WallpaperManager.getInstance(h).getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
            if(colours!=null)system=colours.getPrimaryColor().toArgb();
        }catch(RuntimeException ignored){}
        owner.bind(this);
    }
    void prepare(Bitmap b){
        bitmap=b;lastBlur=lastPixel=-1;soft=null;dirty=true;invalidate();
    }
    void refresh(){
        width=getWidth();height=getHeight();
        base=scene.source()==BLACK?Color.BLACK:scene.source()==SOLID?v[A]:h.design.background();
        ColorMatrix transform=Art.tone(v);colour=transform.getArray();
        brush.setColorFilter(new ColorMatrixColorFilter(transform));
        int axis=v[AXIS];
        gradient=new LinearGradient(0,0,axis==0?0:width,axis==1?0:height,v[A],v[B],Shader.TileMode.CLAMP);
        edge=new RadialGradient(width/2f,height/2f,(float)Math.hypot(width,height)/2f,0,0xff000000,Shader.TileMode.CLAMP);
        if(v[GRAIN]>0 && grain==null)grain=new BitmapShader(Art.noise(),Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);
        if(bitmap!=null){
            if(lastBlur!=v[BLUR]){
                lastBlur=v[BLUR];processed=Art.soften(bitmap,lastBlur);lastPixel=-1;
            }
            if(lastPixel!=v[PIXEL]){
                lastPixel=v[PIXEL];
                int step=Math.max(1,Math.round((1+lastPixel)*processed.getWidth()/(float)bitmap.getWidth()));
                pixels=Art.reduce(processed,step);
            }
            if(v[FROST]==1 && soft==null)soft=Art.soften(bitmap,55);
        }
        dirty=false;
    }
    void place(){
        if(bitmap==null)return;
        int pos=scene.pose(width>height),bw=bitmap.getWidth(),bh=bitmap.getHeight();
        float z=scene.scale(pos,width,height,bw,bh)*(v[PARALLAX]==1?1.05f:1f);
        float dx=Math.max(width*.5f,Math.abs(bw*z-width)/2)*v[pos+2]/100f;
        float dy=Math.max(height*.5f,Math.abs(bh*z-height)/2)*v[pos+3]/100f;
        dx=Math.signum(dx)*Math.min(Math.abs(dx),Math.max(width*.16f,Math.abs(bw*z-width)/2));
        dy=Math.signum(dy)*Math.min(Math.abs(dy),Math.max(height*.16f,Math.abs(bh*z-height)/2));
        matrix.setTranslate(-bw/2f,-bh/2f);matrix.postScale(v[FLIP]==1?-z:z,z);
        matrix.postTranslate(width*(.5f+tiltX)+dx,height*(.5f+tiltY)+dy);matrix.invert(inverse);
    }
    void background(Canvas c,boolean frost){
        if(scene.system())return;
        brush.setAlpha(255);brush.setColor(base);brush.setShader(scene.source()==GRADIENT?gradient:null);
        c.drawRect(0,0,width,height,brush);brush.setShader(null);
        if(bitmap==null)return;
        Bitmap b=frost && soft!=null?soft:pixels;
        c.save();c.concat(matrix);
        brush.setFilterBitmap(frost||v[PIXEL]==0);
        c.drawBitmap(b,null,new Rect(0,0,bitmap.getWidth(),bitmap.getHeight()),brush);
        c.restore();
    }
    int colourAt(float x,float y){
        int rgb=base;
        if(scene.system())rgb=system;
        else{
            if(scene.source()==GRADIENT)rgb=Art.mix(v[A],v[B],v[AXIS]==0?y/height:v[AXIS]==1?x/width:(x*width+y*height)/(width*width+height*height));
            if(bitmap!=null){
                point[0]=x;point[1]=y;inverse.mapPoints(point);
                if(point[0]>=0&&point[0]<bitmap.getWidth()&&point[1]>=0&&point[1]<bitmap.getHeight())
                    rgb=pixels.getPixel(clamp((int)(point[0]*pixels.getWidth()/bitmap.getWidth()),0,pixels.getWidth()-1),
                        clamp((int)(point[1]*pixels.getHeight()/bitmap.getHeight()),0,pixels.getHeight()-1));
            }
            rgb=Art.sample(colour,rgb);
        }
        float edge=(float)(Math.hypot(x-width/2f,y-height/2f)*2/Math.hypot(width,height));
        rgb=Art.mix(rgb,Color.BLACK,edge*v[VIGNETTE]/100f);
        rgb=Art.mix(rgb,Color.BLACK,v[DIM]/100f);
        if(apps.contains((int)x,(int)y))rgb=Art.mix(rgb,Color.BLACK,v[SHADE]/100f);
        return rgb;
    }
    private void statusIcons(){
        if(preview||!showStatus||getPaddingTop()==0)return;
        // Sample both icon clusters, avoiding a central camera cutout.
        float y=getPaddingTop()*.5f,sum=0;
        for(int i=0;i<4;i++){
            float x=width*(.05f+i*.075f);
            sum+=Scene.lum(colourAt(x,y))+Scene.lum(colourAt(width-x,y));
        }
        boolean dark=Scene.darkIcons(sum/8f,iconsSet,darkIcons);
        if(!iconsSet||darkIcons!=dark){
            darkIcons=dark;iconsSet=true;removeCallbacks(applyIcons);post(applyIcons);
        }
    }
    void collect(View view){
        if(view.getVisibility()!=VISIBLE)return;
        if(view instanceof TextView){labels.add((TextView)view);return;}
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)collect(group.getChildAt(i));
        }
    }
    void bounds(TextView text){
        text.getDrawingRect(area);offsetDescendantRectToMyCoords(text,area);
        if(text.getLayout()!=null){
            int l=area.right,r=area.left;
            for(int i=0;i<text.getLayout().getLineCount();i++){
                l=Math.min(l,area.left+text.getCompoundPaddingLeft()+(int)text.getLayout().getLineLeft(i));
                r=Math.max(r,area.left+text.getCompoundPaddingLeft()+(int)Math.ceil(text.getLayout().getLineRight(i)));
            }
            if(r>l){area.left=l;area.right=r;}
        }
    }
    final Paint overlay=new Paint(Paint.ANTI_ALIAS_FLAG);
    @Override protected void dispatchDraw(Canvas c){
        if(getWidth()<=0||getHeight()<=0)return;
        if(dirty||getWidth()!=width||getHeight()!=height)refresh();
        place();background(c,false);
        labels.clear();collect(getChildAt(0));apps.setEmpty();clock.setEmpty();
        int pad=h.dp(6);
        for(TextView t:labels){
            bounds(t);
            if(t instanceof FavouriteLabel)apps.union(area);
            if("time".equals(t.getTag()))clock.set(area);
            if(soft!=null){
                area.inset(-pad,0);clip.reset();clip.addRoundRect(new RectF(area),pad*2,pad*2,Path.Direction.CW);
                c.save();c.clipPath(clip);background(c,true);c.restore();
            }
        }
        if(v[GRAIN]>0){
            overlay.setShader(grain);overlay.setAlpha(v[GRAIN]*55/100);c.drawPaint(overlay);
        }
        if(v[VIGNETTE]>0){
            overlay.setShader(edge);overlay.setAlpha(v[VIGNETTE]*255/100);c.drawPaint(overlay);
        }
        if(v[DIM]>0)c.drawColor(v[DIM]*255/100<<24);
        if(!apps.isEmpty()&&v[SHADE]>0){
            int d=h.dp(55),alpha=v[SHADE]*255/100<<24;
            overlay.setAlpha(255);float f=d/(2f*d+apps.height());
            overlay.setShader(new LinearGradient(0,apps.top-d,0,apps.bottom+d,new int[]{0,alpha,alpha,0},new float[]{0,f,1-f,1},Shader.TileMode.CLAMP));
            c.drawRect(0,apps.top-d,width,apps.bottom+d,overlay);
        }
        overlay.setShader(null);
        statusIcons();
        boolean warn=false;
        for(TextView t:labels){
            bounds(t);
            int rgb=colourAt(area.centerX(),area.centerY());
            if(v[AUTO]==1||h.on("hc",false)){
                int ink=Scene.ink(rgb);
                if(t.getCurrentTextColor()!=ink)t.setTextColor(ink);
            }
            if(v[SHADOW]==1 && t.getShadowRadius()==0)t.setShadowLayer(h.dp(4),0,h.dp(1),
                Scene.lum(t.getCurrentTextColor())>.5f?0xcc000000:0xccffffff);
            int mixed=Art.mix(rgb,t.getCurrentTextColor(),t.getAlpha());
            if(Scene.ratio(mixed,rgb)<3)warn=true;
        }
        if(preview)owner.warning(warn);
        super.dispatchDraw(c);
        if(bitmap!=null && scene.outline.size()>=2){
            mask.reset();
            for(int i=0;i<scene.outline.size();i+=2){
                point[0]=bitmap.getWidth()*scene.outline.get(i)/10000f;
                point[1]=bitmap.getHeight()*scene.outline.get(i+1)/10000f;
                matrix.mapPoints(point);
                if(i==0)mask.moveTo(point[0],point[1]);else mask.lineTo(point[0],point[1]);
            }
            if(preview && owner.tracing){
                overlay.setColor(0xccffffff);overlay.setStyle(Paint.Style.STROKE);overlay.setStrokeWidth(h.dp(5));
                c.drawPath(mask,overlay);overlay.setStyle(Paint.Style.FILL);
            }else if(scene.outline.size()>=6&&!clock.isEmpty()){
                mask.close();c.save();c.clipRect(clock);c.clipPath(mask);background(c,false);
                if(v[DIM]>0)c.drawColor(v[DIM]*255/100<<24);
                c.restore();
            }
        }
    }
    void trace(float x,float y){
        if(bitmap==null||scene.outline.size()>=1024)return;
        point[0]=x;point[1]=y;inverse.mapPoints(point);
        scene.outline.add(clamp(Math.round(point[0]*10000/bitmap.getWidth()),0,10000));
        scene.outline.add(clamp(Math.round(point[1]*10000/bitmap.getHeight()),0,10000));invalidate();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(!preview){iconsSet=false;requestApplyInsets();}
        if(!preview && v[PARALLAX]==1 && !h.getSystemService(android.os.PowerManager.class).isPowerSaveMode()){
            sensors=h.getSystemService(SensorManager.class);
            Sensor g=sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
            if(g!=null)sensors.registerListener(this,g,SensorManager.SENSOR_DELAY_UI);
        }
    }
    void release(){
        stop();bitmap=pixels=processed=soft=null;grain=null;dirty=true;
    }
    void stop(){if(sensors!=null)sensors.unregisterListener(this);sensors=null;}
    @Override protected void onDetachedFromWindow(){removeCallbacks(applyIcons);stop();super.onDetachedFromWindow();}
    public void onAccuracyChanged(Sensor s,int a){}
    public void onSensorChanged(SensorEvent e){
        if(!h.active||bitmap==null)return;
        float x=e.values[0],y=e.values[1];
        if(!started){x0=x;y0=y;started=true;}
        float dx=Math.min(.021f,Math.max(-.021f,(x-x0)*.006f));
        float dy=Math.min(.021f,Math.max(-.021f,(y0-y)*.006f));
        if(Math.abs(dx-tiltX)+Math.abs(dy-tiltY)<.001f)return;
        tiltX+=(dx-tiltX)*.3f;tiltY+=(dy-tiltY)*.3f;postInvalidateOnAnimation();
    }
}
