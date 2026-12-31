"""Exercise HomeBars against minimal framework doubles without an Android device."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

files={
"android/os/Build":"public class Build { public static class VERSION {public static int SDK_INT;} }",
"android/graphics/Color":"public class Color { public static final int TRANSPARENT=0; }",
"android/annotation/TargetApi":"public @interface TargetApi {int value();}",
"android/graphics/Insets":"public class Insets {public int left,top,right,bottom;}",
"android/view/WindowManager":"""public class WindowManager {public static class LayoutParams {
 public static final int LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT=0,LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES=1,FLAG_FULLSCREEN=1024;
 public int layoutInDisplayCutoutMode;
}}""",
"android/view/View":"""public class View {
 public static final int SYSTEM_UI_FLAG_LIGHT_STATUS_BAR=8192,SYSTEM_UI_FLAG_LAYOUT_STABLE=256,
 SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN=1024,SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR=16;
 public int flags,l,t,r,b; public Runnable queued;
 public void post(Runnable job){queued=job;}public void removeCallbacks(Runnable job){if(queued==job)queued=null;}
 public int getPaddingLeft(){return l;}public int getPaddingTop(){return t;}
 public int getPaddingRight(){return r;}public int getPaddingBottom(){return b;}
 public void setPadding(int a,int y,int x,int z){l=a;t=y;r=x;b=z;}
 public int getSystemUiVisibility(){return flags;}public void setSystemUiVisibility(int f){flags=f;}
}""",
"android/view/Window":"""public class Window {
 public int status,nav,flags;public boolean fit=true,contrast=true;
 public WindowManager.LayoutParams lp=new WindowManager.LayoutParams();
 public View v=new View();public WindowInsetsController ctrl=new WindowInsetsController();
 public void setStatusBarColor(int n){status=n;} public void setNavigationBarColor(int n){nav=n;}
 public void setStatusBarContrastEnforced(boolean b){contrast=b;}
 public WindowManager.LayoutParams getAttributes(){return lp;}
 public void setAttributes(WindowManager.LayoutParams p){lp=p;}
 public void setDecorFitsSystemWindows(boolean b){fit=b;}
 public WindowInsetsController getInsetsController(){return ctrl;}
 public View getDecorView(){return v;}
 public void clearFlags(int i){flags&=~i;}public void addFlags(int i){flags|=i;}
}""",
"android/view/DisplayCutout":"""public class DisplayCutout {
 public int getSafeInsetLeft(){return 40;}public int getSafeInsetTop(){return 25;}
 public int getSafeInsetRight(){return 0;}public int getSafeInsetBottom(){return 0;}
}""",
"android/view/WindowInsets":"""public class WindowInsets {
 public static class Type {
 public static int statusBars(){return 1;}public static int navigationBars(){return 2;}
 public static int captionBar(){return 4;}public static int displayCutout(){return 8;}
 }
 public android.graphics.Insets getInsets(int mask){
 android.graphics.Insets result=new android.graphics.Insets();
 if((mask&8)!=0){result.top=25;result.left=40;}
 if((mask&1)!=0)result.top=33;
 if((mask&2)!=0)result.bottom=60;
 return result;}
 public int getSystemWindowInsetLeft(){return 0;}public int getSystemWindowInsetRight(){return 0;}
 public int getSystemWindowInsetTop(){return 33;}public int getSystemWindowInsetBottom(){return 60;}
 public DisplayCutout getDisplayCutout(){return new DisplayCutout();}
}""",
"android/view/WindowInsetsController":"""public class WindowInsetsController {
 public static final int APPEARANCE_LIGHT_STATUS_BARS=8,APPEARANCE_LIGHT_NAVIGATION_BARS=16;
 public int appearance;public boolean hidden;
 public void setSystemBarsAppearance(int value,int mask){appearance=appearance&~mask|value;}
 public void show(int i){hidden=false;}public void hide(int i){hidden=true;}
}""",
"in/stillhome/launcher/BarCheck":"""import android.view.*;import android.os.Build;
public class BarCheck {
 static int passed;
 static void ok(boolean test){if(!test)throw new AssertionError("API "+Build.VERSION.SDK_INT+", test "+passed);passed++;}
 public static void main(String[] args){
 for(int sdk:new int[]{26,28,29,30,34,35}){
  Build.VERSION.SDK_INT=sdk;
  Window w=new Window();HomeBars bars=new HomeBars();View stage=new View();
  boolean modern=sdk>=30;
  bars.apply(w,true,true,true,123);
  ok(w.status==0 && w.nav==123);ok(modern?!w.fit:(w.v.flags&1024)!=0);
  ok(sdk<29||!w.contrast);ok(sdk<28||w.lp.layoutInDisplayCutoutMode==1);
  HomeBars.inset(stage,new WindowInsets(),true);
  ok(stage.t==33 && stage.b==60);ok(stage.l==(sdk<28?0:40));
  HomeBars.icons(w,false);ok(modern?w.ctrl.appearance==16:w.v.flags==1296);
  HomeBars.icons(w,true);ok(modern?w.ctrl.appearance==24:w.v.flags==9488);
  bars.apply(w,true,false,false,123);
  ok(w.status==0 && (modern?w.ctrl.hidden:(w.flags&1024)!=0));
  HomeBars.inset(stage,new WindowInsets(),false);
  ok(stage.t==(sdk>=28?25:0));
  bars.apply(w,false,true,false,123);
  ok(w.status==123&&w.nav==123);ok(w.fit&&w.v.flags==0&&!w.ctrl.hidden&&w.flags==0);
  ok(w.lp.layoutInDisplayCutoutMode==0);
 }
 Window w=new Window();HomeBars b=new HomeBars();w.ctrl=null;
 b.apply(w,true,false,false,0);ok(w.v.queued!=null);
 w.ctrl=new WindowInsetsController();w.v.queued.run();ok(w.ctrl.hidden);
 w.ctrl=null;b.apply(w,true,false,false,0);w.ctrl=new WindowInsetsController();b.apply(w,false,true,false,7);
 ok(!w.ctrl.hidden && w.v.queued==null);
 System.out.println(passed+" simulated system bar checks passed");
 }
}"""
}
root=Path(__file__).resolve().parents[1]
with TemporaryDirectory() as tmp:
    sources=[root/"app/src/main/java/in/stillhome/launcher/HomeBars.java"]
    for cls,body in files.items():
        path=Path(tmp)/(cls+".java")
        path.parent.mkdir(parents=True,exist_ok=True)
        path.write_text("package "+cls.rsplit("/",1)[0].replace("/",".")+";\n"+body,encoding="utf-8")
        sources.append(path)
    run(["javac","-encoding","UTF-8","-d",tmp,*sources],check=True)
    run(["java","-cp",tmp,"in.stillhome.launcher.BarCheck"],check=True)
