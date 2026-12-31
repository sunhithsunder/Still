package in.stillhome.launcher;

import java.time.ZonedDateTime;
import static in.stillhome.launcher.LauncherRules.*;

final class LauncherCheck {
    static int count;
    static void check(boolean ok,String name){
        if(!ok)throw new AssertionError(name);
        count++;
    }
    public static void main(String[] args){
        check(swipe(0,-80,200,1,false,true,true)==UP,"home up");
        check(swipe(0,63,250,1,false,true,true)==DOWN,"home down");
        check(swipe(-80,10,150,1,false,false,false)==LEFT,"horizontal");
        check(swipe(65,-15,150,1,false,false,false)==RIGHT,"horizontal right");
        check(swipe(79,80,200,1,false,true,true)==NONE,"diagonal");
        check(swipe(90,-90,200,1,false,true,true)==NONE,"diagonal up");
        check(swipe(12,-40,200,1,false,true,true)==NONE,"short drag");
        check(swipe(0,-50,180,2,false,true,true)==UP,"high sensitivity");
        check(swipe(0,-80,180,0,false,true,true)==NONE,"low sensitivity");
        check(swipe(0,-90,780,1,false,true,true)==NONE,"slow drag");
        check(swipe(0,-85,180,1,false,true,false)==NONE,"scroll home down");
        check(swipe(0,85,180,1,false,false,true)==NONE,"scroll home up");
        check(swipe(0,85,180,1,true,true,false)==DOWN,"drawer dismissal");
        check(swipe(0,85,180,1,true,false,true)==NONE,"preserve list scroll");
        check(swipe(0,-85,180,1,true,true,true)==NONE,"short list");
        check(swipe(-85,0,180,1,true,true,true)==NONE,"no camera from drawer");
        check(doubleTap(110,8,8,300,48),"nearby second tap");
        check(!doubleTap(360,0,0,300,48),"slow tap");
        check(!doubleTap(130,38,38,300,48),"far diagonal tap");
        check(!doubleTap(12,1,1,300,48),"duplicate event");
        check(key("  Caf\u00e9 ").equals("cafe"),"accents and spaces");
        check(rank("write","notes","write",false,false)==0,"exact alias");
        check(rank("write","notes","notes",false,false)==0,"exact original");
        check(rank("write","notes","no",false,false)==1,"prefix");
        check(rank("write","notes","rit",false,false)==2,"substring");
        check(rank("write","notes","absent",false,false)==-1,"no match");
        check(rank("write","notes","",true,false)==-1,"hidden from drawer");
        check(rank("write","notes","write",true,false)==-1,"hidden alias");
        check(rank("write","notes","notes",false,true)==-1,"excluded");
        check(rank("write","notes","",false,true)==0,"browse excluded");

        long min=Budget.MINUTE;
        check(Budget.nextCheck(4*min,min)==15000,"regular checkpoint");
        check(Budget.nextCheck(min+123,min)==123,"warning deadline");
        check(Budget.nextCheck(min,min)==15000,"after warning");
        check(Budget.nextCheck(50,0)==50,"expiry deadline");
        check(Budget.nextCheck(0,min)==0,"already expired");
        check(Budget.nextCheck(Long.MAX_VALUE,0)==15000,"paused");
        ZonedDateTime wall=ZonedDateTime.parse("2027-01-01T04:00:04+05:30[Asia/Kolkata]");
        check(Budget.interval(1,15001,wall,4)==4000,"no carry across daily reset");
        check(Budget.interval(1,15001,wall,0)==15000,"full elapsed time");
        check(Budget.interval(-1,15001,wall,0)==0,"locked interval");
        check(Budget.interval(15001,15001,wall,0)==0,"duplicate foreground");
        check(Budget.interval(15000,15100,wall,0)==100,"flush on app switch");
        check(Budget.interval(3,20003,wall,0)==20000,"slow callback");
        long left=min*30,elapsed=0;
        int calls=0,warnings=0;
        while(left>0){
            long step=Budget.nextCheck(left,min);
            if(step<=0 || ++calls>1800)throw new AssertionError("invalid schedule");
            left-=step;elapsed+=step;
            if(left==min)warnings++;
        }
        check(calls==120 && elapsed==30*min && warnings==1,"30-minute schedule");
        System.out.println(count+" gesture, search and scheduling checks passed");
    }
}