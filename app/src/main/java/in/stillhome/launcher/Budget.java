package in.stillhome.launcher;

import java.time.ZonedDateTime;
import java.time.LocalDate;

public final class Budget {
    static final long MINUTE = 60000L;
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