package in.stillhome.launcher;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Rules shared by the launcher and the JVM regression checks. */
final class LauncherRules {
    private static final Pattern MARKS=Pattern.compile("\\p{Mn}+");
    static String key(String input){
        return MARKS.matcher(Normalizer.normalize(input.trim().toLowerCase(Locale.ROOT),
                Normalizer.Form.NFD)).replaceAll("");
    }
    static int rank(String name,String original,String query,boolean hidden,boolean excluded){
        if(hidden)return -1;
        if(query.isEmpty())return 0;
        if(excluded)return -1;
        if(name.equals(query)||original.equals(query))return 0;
        if(name.startsWith(query)||original.startsWith(query))return 1;
        return name.contains(query)||original.contains(query)?2:-1;
    }

    static final int NONE=-1, UP=0, DOWN=1, LEFT=2, RIGHT=3;
    static int swipe(float dx,float dy,long elapsed,int sensitivity,boolean drawer,
                     boolean atTop,boolean atBottom){
        float ax=Math.abs(dx),ay=Math.abs(dy);
        int threshold=sensitivity==0?86:sensitivity==2?44:62;
        if(elapsed<0 || elapsed>650 || Math.max(ax,ay)<threshold)return NONE;
        // Don't turn an angled scroll into a camera or settings shortcut.
        if(ay>=1.25f*ax){
            if(dy>0 && atTop)return DOWN;
            if(dy<0 && atBottom && !drawer)return UP;
        }else if(!drawer && ax>=1.25f*ay){
            return dx<0?LEFT:RIGHT;
        }
        return NONE;
    }
    static boolean doubleTap(long interval,float dx,float dy,int timeout,float radius){
        return interval>=40 && interval<=timeout && dx*dx+dy*dy<=radius*radius;
    }
}