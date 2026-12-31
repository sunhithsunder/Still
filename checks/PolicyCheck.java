package in.stillhome.launcher;

import java.time.ZonedDateTime;
import static in.stillhome.launcher.Policy.*;

class PolicyCheck {
    static int count;
    static void check(boolean condition,String reason){
        if(!condition)throw new AssertionError(reason);
        count++;
    }
    static ZonedDateTime when(String s){return ZonedDateTime.parse(s+":00+05:30[Asia/Kolkata]");}
    public static void main(String[] args){
        Policy a=new Policy();
        check(a.evaluate(false).left==UNLIMITED,"off");
        a.daily=30;a.weekly=180;a.group=45;a.session=10;
        check(a.evaluate(true).reason==SESSION,"session first");
        a.used=27*MIN;check(a.evaluate(true).left==3*MIN,"daily first");
        a.groupUsed=44*MIN;check(a.evaluate(true).reason==GROUP,"shared first");
        a.weekUsed=180*MIN;check(a.evaluate(false).reason==WEEK,"weekly expiry");
        a.pass=2*MIN;check(a.evaluate(false).left==2*MIN,"temporary override");
        a.pass=0;check(a.evaluate(true).blocked(),"weekly reblock");
        a.paused=true;check(!a.evaluate(false).blocked(),"paused");
        a=new Policy();a.launchCap=3;a.launches=2;
        check(!a.evaluate(false).blocked(),"final launch allowed");
        a.launches++;check(!a.evaluate(true).blocked(),"last visit remains available");
        check(a.evaluate(false).reason==LAUNCH,"next launch blocked");
        a.launches++;check(a.evaluate(true).blocked(),"extension ends beyond cap");
        a=new Policy();a.session=5;a.sessionUsed=5*MIN;
        check(a.evaluate(true).reason==SESSION,"session expired");
        a.sessionUsed=0;a.cooldown=1;
        check(a.evaluate(false).reason==COOLDOWN,"last millisecond cooldown");
        a.cooldown=0;check(!a.evaluate(false).blocked(),"cooldown expired");
        a.scheduled=0;check(a.evaluate(false).reason==SCHEDULE,"blocked schedule");
        a.pass=100;check(a.evaluate(false).left==100,"ignore during block");
        a=new Policy();a.used=35*MIN;a.daily=30;a.extra=10*MIN;
        check(a.evaluate(false).left==5*MIN,"legacy extension");
        int mon=1,sun=64;
        check(schedule(when("2026-12-28T21:59"),mon,1320,420)==MIN,"next start");
        check(schedule(when("2026-12-28T22:00"),mon,1320,420)==0,"inclusive start");
        check(schedule(when("2026-12-29T06:59"),mon,1320,420)==0,"overnight");
        check(schedule(when("2026-12-29T07:00"),mon,1320,420)>0,"exclusive end");
        check(schedule(when("2026-12-29T23:00"),mon,1320,420)>0,"wrong day");
        check(schedule(when("2026-12-28T00:01"),sun,1320,420)==0,"week boundary");
        check(schedule(when("2026-12-28T09:10"),mon,540,600)==0,"daytime");
        check(schedule(when("2026-12-28T09:10"),0,540,600)==UNLIMITED,"no selected days");
        check(schedule(when("2026-12-28T09:10"),mon,540,540)==UNLIMITED,"empty interval");
        long d=when("2026-12-28T00:01").toLocalDate().toEpochDay();
        check(monday(d)==d && monday(d+6)==d && monday(d+7)==d+7,"calendar weeks");
        check(weekday(d+6)==6 && weekday(d+7)==0,"weekdays");
        check(allowed(0,0,0,0,0,true),"ignore for today");
        check(!allowed(0,0,0,0,0,false),"disable today");
        check(!allowed(0,0,0,0,10,true),"today cannot bypass minutes");
        check(!allowed(2,0,1,2,0,true),"count cap");
        check(!allowed(1,10,6,0,15,true),"minute cap");
        check(allowed(1,10,5,2,15,true),"exact remaining");
        check(!allowed(0,0,-1,0,0,true),"negative");
        int[] delays={5,15,30,60,120,120};
        for(int i=0;i<delays.length;i++)check(delay(i,10,true)==delays[i],"delay "+i);
        check(delay(4,10,false)==10,"fixed delay");
        System.out.println(count+" policy checks passed");
    }
}