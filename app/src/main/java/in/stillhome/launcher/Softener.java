package in.stillhome.launcher;

/** Separable, edge-clamped box passes on a small opaque preview of the source. */
final class Softener {
    static void apply(int[] rgb,int width,int height,int radius){
        if(radius<=0)return;
        if(radius>64||width<=0||height<=0||(long)width*height!=rgb.length)throw new IllegalArgumentException();
        int[] scratch=new int[rgb.length];
        for(int i=0;i<2;i++){
            pass(rgb,scratch,width,height,radius);
            pass(scratch,rgb,height,width,radius);
        }
    }
    static void pass(int[] in,int[] out,int w,int h,int r){
        int count=2*r+1;
        for(int y=0;y<h;y++){
            int base=y*w,red=0,green=0,blue=0;
            for(int x=-r;x<=r;x++){
                int c=in[base+Scene.clamp(x,0,w-1)];
                red+=(c>>>16)&255;green+=(c>>>8)&255;blue+=c&255;
            }
            for(int x=0;x<w;x++){
                out[x*h+y]=0xff000000|(red/count)<<16|(green/count)<<8|blue/count;
                int a=in[base+Math.max(0,x-r)],b=in[base+Math.min(w-1,x+r+1)];
                red+=((b>>>16)&255)-((a>>>16)&255);
                green+=((b>>>8)&255)-((a>>>8)&255);
                blue+=(b&255)-(a&255);
            }
        }
    }
}
