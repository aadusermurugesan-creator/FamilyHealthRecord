package com.tsi.kidsmed.logic;

import java.util.TimeZone;

/** When to remind the user to make a backup. */
public final class BackupAge {
    public static final int REMIND_AFTER_DAYS = 30;

    private BackupAge() { }

    /** Whole days from the last backup to today, or -1 if there is none. */
    public static long days(String last, String today) {
        TimeZone utc = TimeZone.getTimeZone("UTC");
        long from = MedicinePlanner.triggerAt(last, "00:00", utc);
        long to = MedicinePlanner.triggerAt(today, "00:00", utc);
        if (from == -1 || to == -1) {
            return -1;
        }
        // A backup dated in the future (clock set back) cannot be trusted.
        return to < from ? -1 : (to - from) / (24L * 60 * 60 * 1000);
    }

    public static boolean isDue(String last, String today) {
        long days = days(last, today);
        return days == -1 || days >= REMIND_AFTER_DAYS;
    }
}
