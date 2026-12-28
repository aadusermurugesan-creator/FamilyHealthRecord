package com.tsi.kidsmed.logic;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.TreeSet;

/**
 * Times of medicine reminders. Times are stored as "HH:mm" text joined by commas, and are always
 * those the user entered: nothing here suggests a time.
 */
public final class MedicinePlanner {
    private MedicinePlanner() { }

    public static String time(int hour, int minute) {
        return String.format(Locale.ROOT, "%02d:%02d", hour, minute);
    }

    /** The valid times in the text, sorted and without repeats. */
    public static List<String> times(String text) {
        TreeSet<String> times = new TreeSet<String>();
        if (text != null) {
            for (String part : text.split(",")) {
                if (part.matches("([01][0-9]|2[0-3]):[0-5][0-9]")) {
                    times.add(part);
                }
            }
        }
        return new ArrayList<String>(times);
    }

    public static String join(Iterable<String> times) {
        StringBuilder text = new StringBuilder();
        for (String time : times) {
            text.append(text.length() == 0 ? "" : ",").append(time);
        }
        return text.toString();
    }

    /** "14:05" shown as "2:05 PM". */
    public static String display(String time) {
        return display(time, false);
    }

    /**
     * Stored times are always "HH:mm". They are shown as "14:05" when the phone is set to a
     * 24-hour clock and as "2:05 PM" otherwise.
     */
    public static String display(String time, boolean is24Hour) {
        int hour = Integer.parseInt(time.substring(0, 2));
        if (is24Hour) {
            return time;
        }
        return (hour % 12 == 0 ? 12 : hour % 12) + time.substring(2) + (hour < 12 ? " AM" : " PM");
    }

    /** Both ends are included. ISO dates compare as text. */
    public static boolean isActive(String start, String end, String date) {
        return Dates.isValid(date) && date.compareTo(start) >= 0 && date.compareTo(end) <= 0;
    }

    public static long triggerAt(String date, String time, TimeZone zone) {
        int[] p = Dates.parse(date);
        if (p == null || times(time).size() != 1) {
            return -1;
        }
        Calendar c = new GregorianCalendar(zone, Locale.ROOT);
        c.clear();
        c.set(p[0], p[1] - 1, p[2], Integer.parseInt(time.substring(0, 2)),
                Integer.parseInt(time.substring(3)));
        return c.getTimeInMillis();
    }

    /** The first date on which this time is still ahead, or null when the course has ended. */
    public static String nextDate(String start, String end, String time, long now,
            TimeZone zone) {
        if (!Dates.isValid(start) || !Dates.isValid(end)) {
            return null;
        }
        String today = Dates.today(now, zone);
        String date = today.compareTo(start) < 0 ? start : today;
        while (date.compareTo(end) <= 0) {
            if (triggerAt(date, time, zone) > now) {
                return date;
            }
            date = Dates.addDays(date, 1);
        }
        return null;
    }

    /**
     * The alarms to arm for a reminder, as {date, time} pairs. A paused reminder arms nothing; it
     * keeps its data, and resuming it plans the same alarms again.
     */
    public static List<String[]> planned(boolean paused, String start, String end,
            String timesText, long now, TimeZone zone) {
        List<String[]> alarms = new ArrayList<String[]>();
        if (paused) {
            return alarms;
        }
        for (String time : times(timesText)) {
            String date = nextDate(start, end, time, now, zone);
            if (date != null) {
                alarms.add(new String[] {date, time});
            }
        }
        return alarms;
    }

    /** True when a dose of the reminder may be shown on this date. */
    public static boolean shows(boolean paused, String start, String end, String date) {
        return !paused && isActive(start, end, date);
    }

    /**
     * Position of the date within a course, as {day, total}: "Day 3 of 5". Before the start it is
     * day 0, after the end the last day. Null when a date is not valid.
     */
    public static int[] progress(String start, String end, String today) {
        int[] s = Dates.parse(start);
        int[] e = Dates.parse(end);
        if (s == null || e == null || !Dates.isValid(today) || end.compareTo(start) < 0) {
            return null;
        }
        int total = 1;
        for (String d = start; d.compareTo(end) < 0 && total < 4000; d = Dates.addDays(d, 1)) {
            total++;
        }
        int day = 0;
        if (today.compareTo(start) >= 0) {
            day = 1;
            for (String d = start; d.compareTo(today) < 0 && day < total; d = Dates.addDays(d, 1)) {
                day++;
            }
        }
        return new int[] {day, total};
    }

    /** Identifies one dose: reminder, day and time. */
    public static String key(long reminderId, String date, String time) {
        return reminderId + "|" + date + "|" + time;
    }

    /**
     * For an alarm that was armed for armedDate and has not been delivered: the latest day on
     * which this time has passed, or null if the alarm is not yet due. An armed alarm proves that
     * the reminder existed before that dose, so earlier doses are never reported.
     */
    public static String missedDate(String armedDate, String time, long now, TimeZone zone) {
        long at = triggerAt(armedDate, time, zone);
        if (at == -1 || at > now) {
            return null;
        }
        String date = Dates.today(now, zone);
        if (triggerAt(date, time, zone) > now) {
            date = Dates.addDays(date, -1);
        }
        return date.compareTo(armedDate) >= 0 ? date : null;
    }
}
