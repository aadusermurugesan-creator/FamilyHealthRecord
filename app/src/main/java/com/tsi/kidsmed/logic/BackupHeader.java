package com.tsi.kidsmed.logic;

import java.util.TimeZone;

/**
 * The header of the backup screen. "Your records are safe" is said only when a backup that was
 * written and checked exists from the last 30 days and the last automatic attempt did not fail.
 */
public final class BackupHeader {
    public enum Day { TODAY, YESTERDAY, OTHER }

    public final boolean safe;
    /** True when an automatic backup is set up and its last attempt failed. */
    public final boolean failed;
    public final Day day;
    /** ISO date of the latest backup, or "" when there is none. */
    public final String date;
    /** "HH:mm" of the latest backup, or "" when only a date is known (manual backups). */
    public final String time;

    private BackupHeader(boolean safe, boolean failed, Day day, String date, String time) {
        this.safe = safe;
        this.failed = failed;
        this.day = day;
        this.date = date;
        this.time = time;
    }

    /**
     * @param manualDate ISO date of the last manual backup, or ""
     * @param autoAt time of the last successful automatic backup in milliseconds, or 0
     * @param autoFailed whether the last automatic attempt failed
     */
    public static BackupHeader of(String manualDate, long autoAt, boolean autoFailed, long now,
            TimeZone zone) {
        String today = Dates.today(now, zone);
        String date = Dates.isValid(manualDate) ? manualDate : "";
        if (date.compareTo(today) > 0) {
            // Clock set back: a backup dated in the future proves nothing.
            date = "";
        }
        String time = "";
        // An automatic backup stamped in the future is ignored as well.
        if (autoAt > 0 && autoAt <= now) {
            String autoDate = Dates.today(autoAt, zone);
            if (date.isEmpty() || autoDate.compareTo(date) >= 0) {
                date = autoDate;
                java.util.Calendar c = java.util.Calendar.getInstance(zone);
                c.setTimeInMillis(autoAt);
                time = MedicinePlanner.time(c.get(java.util.Calendar.HOUR_OF_DAY),
                        c.get(java.util.Calendar.MINUTE));
            }
        }
        boolean recent = !date.isEmpty() && !BackupAge.isDue(date, today);
        Day day = date.equals(today) ? Day.TODAY
                : date.equals(Dates.addDays(today, -1)) ? Day.YESTERDAY : Day.OTHER;
        return new BackupHeader(recent && !autoFailed, autoFailed, day, date, time);
    }

    public String title(Words w) {
        return safe ? w.text("backup_title_safe") : w.text("backup_title_make");
    }

    /**
     * "Last backup today, 10:20", or the "no recent backup" line. timeShown is the time already
     * written in the phone's clock style.
     */
    public String line(Words w, String timeShown) {
        if (!safe) {
            return failed ? w.text("backup_line_failed") : w.text("backup_line_none");
        }
        boolean withTime = !time.isEmpty() && timeShown != null && !timeShown.isEmpty();
        switch (day) {
            case TODAY:
                return withTime ? w.text("backup_line_today", timeShown)
                        : w.text("backup_line_today_nt");
            case YESTERDAY:
                return withTime ? w.text("backup_line_yesterday", timeShown)
                        : w.text("backup_line_yesterday_nt");
            default:
                return withTime ? w.text("backup_line_date", Dates.display(date), timeShown)
                        : w.text("backup_line_date_nt", Dates.display(date));
        }
    }
}
