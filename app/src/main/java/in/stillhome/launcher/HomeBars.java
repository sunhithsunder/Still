package in.stillhome.launcher;

import android.graphics.Color;
import android.os.Build;
import android.view.*;

/** Only a real wallpaper on Home draws behind the status bar. */
final class HomeBars {
    private Runnable pending;

    void apply(Window window,boolean wallpaper,boolean showStatus,boolean light,int background){
        window.setStatusBarColor(wallpaper?Color.TRANSPARENT:background);
        window.setNavigationBarColor(background);
        if(Build.VERSION.SDK_INT>=29)window.setStatusBarContrastEnforced(!wallpaper);
        if(Build.VERSION.SDK_INT>=28){
            WindowManager.LayoutParams lp=window.getAttributes();
            int mode=wallpaper?WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    :WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
            if(lp.layoutInDisplayCutoutMode!=mode){
                lp.layoutInDisplayCutoutMode=mode;window.setAttributes(lp);
            }
        }
        if(Build.VERSION.SDK_INT>=30){
            window.setDecorFitsSystemWindows(!wallpaper);
            View decor=window.getDecorView();
            if(pending!=null){decor.removeCallbacks(pending);pending=null;}
            WindowInsetsController controller=window.getInsetsController();
            if(controller!=null)configure(controller,showStatus,light);
            else{
                // A first render can precede attachment. A newer page cancels this request.
                pending=()->{
                    pending=null;
                    WindowInsetsController attached=window.getInsetsController();
                    if(attached!=null)configure(attached,showStatus,light);
                };
                decor.post(pending);
            }
        }else{
            int flags=light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0;
            if(wallpaper)flags|=View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
            window.getDecorView().setSystemUiVisibility(flags);
            if(showStatus)window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            else window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }
    }

    @android.annotation.TargetApi(30)
    private static void configure(WindowInsetsController controller,boolean visible,boolean light){
        int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                |WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        controller.setSystemBarsAppearance(light?mask:0,mask);
        if(visible)controller.show(WindowInsets.Type.statusBars());
        else controller.hide(WindowInsets.Type.statusBars());
    }

    static void icons(Window window,boolean dark){
        if(Build.VERSION.SDK_INT>=30){
            int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
            WindowInsetsController controller=window.getInsetsController();
            if(controller!=null)controller.setSystemBarsAppearance(dark?mask:0,mask);
        }else{
            View decor=window.getDecorView();
            int mask=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR,flags=decor.getSystemUiVisibility();
            decor.setSystemUiVisibility(dark?flags|mask:flags&~mask);
        }
    }

    // Stage paints before it dispatches children. Only the child viewport gets padding.
    static void inset(View stage,WindowInsets insets,boolean showStatus){
        int l,t,r,b;
        if(Build.VERSION.SDK_INT>=30){
            int types=WindowInsets.Type.navigationBars() | WindowInsets.Type.captionBar()
                    | WindowInsets.Type.displayCutout();
            if(showStatus)types|=WindowInsets.Type.statusBars();
            android.graphics.Insets safe=insets.getInsets(types);
            l=safe.left;t=safe.top;r=safe.right;b=safe.bottom;
        }else{
            l=insets.getSystemWindowInsetLeft();r=insets.getSystemWindowInsetRight();
            t=showStatus?insets.getSystemWindowInsetTop():0;b=insets.getSystemWindowInsetBottom();
            if(Build.VERSION.SDK_INT>=28){
                DisplayCutout c=insets.getDisplayCutout();
                if(c!=null){
                    l=Math.max(l,c.getSafeInsetLeft());t=Math.max(t,c.getSafeInsetTop());
                    r=Math.max(r,c.getSafeInsetRight());b=Math.max(b,c.getSafeInsetBottom());
                }
            }
        }
        if(stage.getPaddingLeft()!=l||stage.getPaddingTop()!=t||stage.getPaddingRight()!=r||stage.getPaddingBottom()!=b)
            stage.setPadding(l,t,r,b);
    }
}
