package com.tsi.kidsmed.logic;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

/** Works out reminder times: 9 AM local time on the day before and on the due date. */
public final class ReminderPlanner {
    public static final int HOUR = 9;
    public static final int DAY_BEFORE = 0;
    public static final int ON_DAY = 1;

    /** One reminder: which kind, and when. */
    public static class Reminder {
        public final int kind;
        public final long atMillis;

        Reminder(int kind, long atMillis) {
            this.kind = kind;
            this.atMillis = atMillis;
        }
    }

    private ReminderPlanner() { }

    /** 9 AM of the reminder day in the given zone, or -1 for an invalid date. */
    public static long triggerAt(String dueDate, int kind, TimeZone zone) {
        String day = kind == DAY_BEFORE ? Dates.addDays(dueDate, -1) : dueDate;
        int[] p = Dates.parse(day);
        if (p == null) {
            return -1;
        }
        Calendar c = new GregorianCalendar(zone, Locale.ROOT);
        c.clear();
        c.set(p[0], p[1] - 1, p[2], HOUR, 0, 0);
        return c.getTimeInMillis();
    }

    /** Reminders that are still in the future. */
    public static List<Reminder> upcoming(String dueDate, long now, TimeZone zone) {
        List<Reminder> result = new ArrayList<Reminder>();
        for (int kind = DAY_BEFORE; kind <= ON_DAY; kind++) {
            long at = triggerAt(dueDate, kind, zone);
            if (at > now) {
                result.add(new Reminder(kind, at));
            }
        }
        return result;
    }

    /**
     * The kind of an alarm that was set earlier, is now due and may not have been delivered yet
     * (alarms are inexact, so they can arrive well after 9 AM), or -1. Re-arming cancels it and
     * cannot set it again, so the caller has to show it.
     */
    public static int cancelledBeforeDelivery(String dueDate, long id, Set<String> wasScheduled,
            long now, TimeZone zone) {
        int kind = missedToday(dueDate, now, zone);
        return kind != -1 && wasScheduled.contains(key(id, kind)) ? kind : -1;
    }

    /** Identifies one alarm in the stored list of scheduled alarms. */
    public static String key(long id, int kind) {
        return id + ":" + kind;
    }

    /**
     * The reminder that should already have been shown today (9 AM has passed on the day before
     * or the due date), or -1. Used to recover a reminder lost while the phone was off.
     */
    public static int missedToday(String dueDate, long now, TimeZone zone) {
        String today = Dates.today(now, zone);
        for (int kind = DAY_BEFORE; kind <= ON_DAY; kind++) {
            long at = triggerAt(dueDate, kind, zone);
            if (at != -1 && at <= now && today.equals(Dates.today(at, zone))) {
                return kind;
            }
        }
        return -1;
    }
}
