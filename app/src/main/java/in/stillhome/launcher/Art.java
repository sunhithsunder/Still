package in.stillhome.launcher;

import android.graphics.*;
import android.media.ExifInterface;
import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.util.*;
import static in.stillhome.launcher.Scene.*;

/** Gallery images are sampled and re-encoded locally, without EXIF metadata. */
final class Art {
    static File path(Context c,String id){
        if(!id.matches(ConfigFile.ID))throw new IllegalArgumentException();
        return new File(c.getFilesDir(),"scene-"+id);
    }
    static String load(Context c,Uri uri)throws IOException{
        if(!"content".equals(uri.getScheme()))throw new IOException();
        File tmp=File.createTempFile("image",null,c.getCacheDir());
        try{
            try(InputStream in=c.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){
                if(in==null)throw new IOException();
                byte[] buf=new byte[16384];int size=0,n;
                while((n=in.read(buf))!=-1){
                    if(n==0||(size+=n)>48*1024*1024)throw new IOException();
                    out.write(buf,0,n);
                }
            }
            BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(tmp.getPath(),o);
            if(o.outWidth<1||o.outHeight<1||Math.max(o.outWidth,o.outHeight)>65535)throw new IOException();
            o.inJustDecodeBounds=false;o.inSampleSize=1;
            while((long)o.outWidth*o.outHeight/o.inSampleSize/o.inSampleSize>3200000 ||
                   Math.max(o.outWidth,o.outHeight)/o.inSampleSize>3500)o.inSampleSize*=2;
            Bitmap b=BitmapFactory.decodeFile(tmp.getPath(),o);
            if(b==null)throw new IOException();
            int orientation=1;
            try{orientation=new ExifInterface(tmp.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);}
            catch(IOException ignored){}
            Matrix m=new Matrix();
            switch(orientation){
                case 2:m.setScale(-1,1);break;
                case 3:m.setRotate(180);break;
                case 4:m.setScale(1,-1);break;
                case 5:m.setRotate(90);m.postScale(-1,1);break;
                case 6:m.setRotate(90);break;
                case 7:m.setRotate(-90);m.postScale(-1,1);break;
                case 8:m.setRotate(-90);break;
            }
            if(!m.isIdentity())b=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);
            String id=UUID.randomUUID().toString();
            File dest=path(c,id);
            try(OutputStream out=new FileOutputStream(dest)){
                if(!b.compress(Bitmap.CompressFormat.JPEG,94,out))throw new IOException();
            }catch(IOException err){dest.delete();throw err;}
            return id;
        }finally{tmp.delete();}
    }
    static Bitmap picture(Context h,Scene s){
        if(s.source()==PHOTO)return BitmapFactory.decodeFile(path(h,s.photo).getPath());
        if(s.source()<6)return null;
        int n=s.source()-6;
        int[][] palettes={{0xff141d32,0xff758aa0,0xfff2d6ac,0xff3f5365,0xff27394d,0xff142334},
            {0xffbd8270,0xfff9daaf,0xffffedc0,0xffd89068,0xffa45b4a,0xff603941},
            {0xff08292c,0xffa7c2ad,0xffe8e9cb,0xff507875,0xff214e4c,0xff0d3333}};
        int[] c=palettes[n];Bitmap out=Bitmap.createBitmap(1200,1800,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(out);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0,0,0,1300,c[0],c[1],Shader.TileMode.CLAMP));
        canvas.drawPaint(p);p.setShader(null);p.setColor(c[2]);
        canvas.drawCircle(n==0?810:430,n==1?725:566,n==2?187:115,p);
        Random random=new Random(33);
        if(n==0)for(int i=0;i<145;i++){
            p.setAlpha(36+random.nextInt(150));canvas.drawCircle(random.nextInt(1200),random.nextInt(820),random.nextFloat()*2.4f,p);
        }
        for(int layer=0;layer<3;layer++){
            int y=820+layer*194;
            Path r=new Path();r.moveTo(0,1800);r.lineTo(0,y);
            if(n==0){
                for(int j=0;j<=60;j++)r.lineTo(j*20,y+(float)(115*Math.sin(.13*j+layer*4)+48*Math.cos(j*.28))+random.nextInt(26));
            }else if(n==1){
                r.cubicTo(365,y+370-layer*270,655,y-374+layer*300,1200,y+90);
            }else{
                for(int j=0;j<=240;j++){
                    int x=j*5;float level=y+(float)Math.sin(j*.02+layer*3)*95;
                    r.lineTo(x,level-random.nextInt(38));r.lineTo(x+3,level);
                }
            }
            r.lineTo(1200,1800);r.close();p.setColor(c[3+layer]);canvas.drawPath(r,p);
        }
        return out;
    }
    static ColorMatrix tone(int[] v){
        ColorMatrix m=new ColorMatrix();
        m.setSaturation(v[SAT]*(100-v[GRAY])/10000f);
        float c=v[CONTRAST]/100f,b=v[BRIGHT]/100f,t=v[TEMP]*.52f,x=128*(1-c)*b;
        c*=b;
        m.postConcat(new ColorMatrix(new float[]{c,0,0,0,x+t,0,c,0,0,x,0,0,c,0,x-t,0,0,0,1,0}));
        switch(v[FILTER]){
            case 1:
                float[] a=new float[20];a[18]=1;
                for(int i=0;i<3;i++){
                    int k=16-8*i,lo=(v[DUO_A]>>k)&255,hi=(v[DUO_B]>>k)&255;
                    float diff=(hi-lo)/255f;
                    a[5*i]=diff*.213f;a[5*i+1]=diff*.715f;a[5*i+2]=diff*.072f;a[5*i+4]=lo;
                }
                m.postConcat(new ColorMatrix(a));break;
            case 2:m.postConcat(new ColorMatrix(new float[]{.393f,.769f,.189f,0,0,.349f,.686f,.168f,0,0,.272f,.534f,.131f,0,0,0,0,0,1,0}));break;
            case 3:m.postConcat(new ColorMatrix(new float[]{.91f,.03f,0,0,23,0,.86f,0,0,20,0,.04f,.74f,0,19,0,0,0,1,0}));break;
            case 4:m.postConcat(new ColorMatrix(new float[]{.72f,0,.15f,0,9,0,.91f,0,0,14,.07f,0,.89f,0,27,0,0,0,1,0}));break;
        }
        return m;
    }
    static int sample(float[] m,int rgb){
        int c=0xff000000;
        for(int i=0;i<3;i++){
            int j=i*5;
            int n=Math.round(m[j]*Color.red(rgb)+m[j+1]*Color.green(rgb)+m[j+2]*Color.blue(rgb)+m[j+4]);
            c|=clamp(n,0,255)<<(16-i*8);
        }
        return c;
    }
    static int mix(int a,int b,float t){
        t=Math.max(0,Math.min(1,t));int c=0xff000000;
        for(int shift=0;shift<=16;shift+=8)c|=Math.round((a>>shift&255)*(1-t)+(b>>shift&255)*t)<<shift;
        return c;
    }
    static Bitmap noise(){
        int[] pixels=new int[128*128];Random rand=new Random(6);
        for(int i=0;i<pixels.length;i++)pixels[i]=rand.nextBoolean()?0xffffffff:0xff000000;
        return Bitmap.createBitmap(pixels,128,128,Bitmap.Config.ARGB_8888);
    }
    static Bitmap soften(Bitmap source,int level){
        if(level==0)return source;
        int target=level<10?384:192;
        int scale=Math.max(1,(Math.max(source.getWidth(),source.getHeight())+target-1)/target);
        Bitmap reduced=reduce(source,scale);
        int w=reduced.getWidth(),h=reduced.getHeight();
        int[] data=new int[w*h];reduced.getPixels(data,0,w,0,0,w,h);
        Softener.apply(data,w,h,Math.max(1,Math.round(Math.max(w,h)*level/1600f)));
        return Bitmap.createBitmap(data,w,h,Bitmap.Config.ARGB_8888);
    }
    static Bitmap reduce(Bitmap b,int step){
        if(step<=1)return b;
        return Bitmap.createScaledBitmap(b,Math.max(1,b.getWidth()/step),Math.max(1,b.getHeight()/step),true);
    }
}
