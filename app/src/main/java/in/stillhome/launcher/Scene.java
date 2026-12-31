package in.stillhome.launcher;

import java.util.*;

/** A portable set of wallpaper parameters. Coordinates are independent of display density. */
final class Scene {
    static final int SOURCE=0, A=1,B=2, AXIS=3, BLUR=4,BRIGHT=5,SAT=6,CONTRAST=7,GRAY=8,DIM=9,
        TEMP=10,VIGNETTE=11,GRAIN=12,AUTO=13,SHADOW=14,SHADE=15,FROST=16,PARALLAX=17,
        FILTER=18,PIXEL=19,DUO_A=20,DUO_B=21,LOCK=22,FLIP=23,PORTRAIT=24,LANDSCAPE=28;
    static final int THEME=0,SYSTEM=1,SOLID=2,BLACK=3,GRADIENT=4,PHOTO=5;
    static final int[] DEFAULT={0,0xff182536,0xffb58172,0,0,100,100,100,0,0,0,0,0,1,0,0,0,0,0,0,
        0xff172033,0xfffed9a1,0,0,0,100,0,0,0,100,0,0};
    final int[] v=DEFAULT.clone();
    String photo="";
    final ArrayList<Integer> outline=new ArrayList<>();
    int source(){return v[SOURCE];}
    boolean system(){return source()==SYSTEM;}
    String encode(){
        StringBuilder s=new StringBuilder(photo);
        for(int i:v)s.append(',').append(i);
        for(int i:outline)s.append(',').append(i);
        return s.toString();
    }
    static Scene parse(String data){
        Scene s=new Scene();
        if(data.isEmpty())return s;
        String[] p=data.split(",",-1);
        if(p.length<33||p.length>1057||(p.length&1)==0)throw new IllegalArgumentException();
        s.photo=p[0];
        for(int i=0;i<s.v.length;i++){
            int n=Integer.parseInt(p[i+1]);
            int lo=0,hi=100;
            switch(i){
                case SOURCE:hi=8;break;
                case A:case B:case DUO_A:case DUO_B:lo=Integer.MIN_VALUE;hi=-1;break;
                case AXIS:case PORTRAIT:case LANDSCAPE:hi=2;break;
                case CONTRAST:hi=200;break;
                case TEMP:lo=-100;break;
                case AUTO:case SHADOW:case FROST:case PARALLAX:case LOCK:case FLIP:hi=1;break;
                case FILTER:hi=4;break;
                case 25:case 29:lo=50;hi=400;break;
                case 26:case 27:case 30:case 31:lo=-100;break;
            }
            if(n<lo||n>hi||hi==-1&&(n>>>24)!=255)throw new IllegalArgumentException();
            s.v[i]=n;
        }
        if(s.source()==PHOTO?!s.photo.matches(ConfigFile.ID):!s.photo.isEmpty())throw new IllegalArgumentException();
        for(int i=33;i<p.length;i++){
            int q=Integer.parseInt(p[i]);
            if(q<0||q>10000)throw new IllegalArgumentException();
            s.outline.add(q);
        }
        return s;
    }
    static boolean portable(Object value){
        try{return value instanceof String && parse((String)value).source()!=PHOTO;}
        catch(RuntimeException bad){return false;}
    }
    static int clamp(int v,int lo,int hi){return Math.min(hi,Math.max(lo,v));}
    int pose(boolean wide){return wide?LANDSCAPE:PORTRAIT;}
    float scale(int pos,int w,int h,int bw,int bh){
        float x=(float)w/bw,y=(float)h/bh;
        return (v[pos]==0?Math.max(x,y):v[pos]==1?Math.min(x,y):1f)*v[pos+1]/100f;
    }
    static float channel(int n){
        float x=(n&255)/255f;
        return x<=.04045f?x/12.92f:(float)Math.pow((x+.055)/1.055,2.4);
    }
    static float lum(int c){return .2126f*channel(c>>16)+.7152f*channel(c>>8)+.0722f*channel(c);}
    static float ratio(int a,int b){
        float x=lum(a)+.05f,y=lum(b)+.05f;
        return Math.max(x,y)/Math.min(x,y);
    }
    // Keep parallax near the contrast boundary from flashing the status icons.
    static boolean darkIcons(float luminance,boolean initialised,boolean previous){
        if(initialised && luminance>=.155f && luminance<=.205f)return previous;
        return luminance>.179f;
    }
    static int ink(int bg){return lum(bg)>.179f?0xff000000:0xffffffff;}
}
