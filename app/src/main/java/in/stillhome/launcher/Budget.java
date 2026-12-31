package in.stillhome.launcher;

import java.time.ZonedDateTime;
import java.time.LocalDate;

public final class Budget {
    static final long MINUTE = 60000L;
    static final long CHECKPOINT = 15000L;
    static long nextCheck(long left,long warning){
        if(left<=0)return 0;
        long next=left>warning && warning>0 ? left-warning : left;
        return Math.min(next,CHECKPOINT);
    }
    static long interval(long start,long end,ZonedDateTime now,int resetHour){
        if(start<0 || end<=start)return 0;
        LocalDate date=LocalDate.ofEpochDay(day(now,resetHour));
        long reset=date.atTime(resetHour,0).atZone(now.getZone()).toInstant().toEpochMilli();
        return Math.min(end-start,Math.max(0,now.toInstant().toEpochMilli()-reset));
    }
    static long day(ZonedDateTime now, int resetHour) {
        LocalDate d = now.toLocalDate();
        return (now.getHour() < resetHour ? d.minusDays(1) : d).toEpochDay();
    }

    long day, used, extra;
    boolean paused;
    Budget(long day, long used, long extra, boolean paused) {
        this.day = day;
        this.used = used;
        this.extra = extra;
        this.paused = paused;
    }
    void tick(long today, long delta, boolean active) {
        if (day != today) {
            day = today;
            used = extra = 0;
            paused = false;
        }
        if (active) used += Math.max(0, delta);
    }
    long remaining(int minutes) {
        if (minutes <= 0 || paused) return Long.MAX_VALUE;
        return Math.max(0, minutes * MINUTE + extra - used);
    }
    void ignore(int minutes, int grant) {
        if (grant <= 0) paused = true;
        else extra = Math.max(0, used - minutes * MINUTE) + grant * MINUTE;
    }
}
