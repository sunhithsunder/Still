package in.stillhome.launcher;

import java.time.*;

final class Policy {
    static final long MIN=60000L, UNLIMITED=Long.MAX_VALUE;
    static final int CLEAR=0, DAY=1, WEEK=2, GROUP=3, SESSION=4, COOLDOWN=5,
        LAUNCH=6, SCHEDULE=7, EXTENSION=8, PAUSED=9;
    static class Gate {
        int reason=CLEAR;
        long left=UNLIMITED;
        void consider(int why,long time){
            time=Math.max(0,time);
            if(time<left){left=time;reason=why;}
        }
        boolean blocked(){return left==0;}
    }
    static long monday(long day){return day-Math.floorMod(day+3L,7L);}
    static int weekday(long day){return (int)(day-monday(day));}
    static int delay(int count,int fixed,boolean progressive){
        if(!progressive)return fixed;
        return new int[]{5,15,30,60,120}[Math.max(0,Math.min(4,count))];
    }
    static boolean allowed(int count,int granted,int request,int maxCount,int maxMinutes,boolean allDay){
        if(maxCount>0 && count>=maxCount)return false;
        if(request==0)return allDay && maxMinutes==0;
        return request>0 && request<=1440 && (maxMinutes==0 || granted+request<=maxMinutes);
    }
    // The selected day is the day a block starts, including overnight blocks.
    static long schedule(ZonedDateTime now,int days,int from,int until){
        if(days==0 || from==until)return UNLIMITED;
        long next=UNLIMITED;
        LocalDate date=now.toLocalDate();
        for(int offset=-1;offset<=7;offset++){
            LocalDate d=date.plusDays(offset);
            if((days & (1<<(d.getDayOfWeek().getValue()-1)))==0)continue;
            ZonedDateTime start=d.atTime(from/60,from%60).atZone(now.getZone());
            ZonedDateTime end=d.plusDays(until<from?1:0).atTime(until/60,until%60).atZone(now.getZone());
            if(!now.isBefore(start) && now.isBefore(end))return 0;
            if(now.isBefore(start))next=Math.min(next,Math.max(1,Duration.between(now,start).toMillis()));
        }
        return next;
    }
    int daily,weekly,session,launchCap,launches,group;
    long used,weekUsed,sessionUsed,groupUsed,extra,pass,cooldown,scheduled=UNLIMITED;
    boolean paused;
    Gate evaluate(boolean foreground){
        Gate g=new Gate();
        if(paused){g.reason=PAUSED;return g;}
        if(pass>0){g.consider(EXTENSION,pass);return g;}
        if(scheduled==0)g.consider(SCHEDULE,0);
        if(cooldown>0)g.consider(COOLDOWN,0);
        if(launchCap>0 && (foreground?launches>launchCap:launches>=launchCap))g.consider(LAUNCH,0);
        if(daily>0)g.consider(DAY,daily*MIN+extra-used);
        if(weekly>0)g.consider(WEEK,weekly*MIN-weekUsed);
        if(group>0)g.consider(GROUP,group*MIN-groupUsed);
        if(session>0)g.consider(SESSION,session*MIN-sessionUsed);
        return g;
    }
}
