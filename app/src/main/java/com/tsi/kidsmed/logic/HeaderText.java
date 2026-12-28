package com.tsi.kidsmed.logic;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The words in the gradient headers. They are status-first and contextual: what is left today,
 * who the screen is about, what is next. Everything comes from {@link Words}, and nothing is
 * invented: a part with no data is left out.
 */
public final class HeaderText {
    public static final String SEPARATOR = " \u00b7 ";

    private HeaderText() { }

    // ---- Home ----

    /** "TUESDAY, 22 DEC"; in Tamil the date is localized and not forced to capitals. */
    public static String eyebrow(long now, TimeZone zone, Locale locale) {
        SimpleDateFormat format = new SimpleDateFormat("EEEE, d MMM", locale);
        format.setTimeZone(zone);
        String text = format.format(new Date(now));
        return "ta".equals(locale.getLanguage()) ? text : text.toUpperCase(locale);
    }

    /** Doses planned today (not paused) and how many of them were taken. */
    public static String homeTitle(Words w, int planned, int taken) {
        return homeTitle(w, planned, taken, 0);
    }

    /**
     * A missed dose (untaken and more than two hours late) is never counted as "left" and never
     * hidden: "All doses taken" is said only when every planned dose was taken.
     */
    public static String homeTitle(Words w, int planned, int taken, int missed) {
        if (planned <= 0) {
            return w.text("home_idle");
        }
        int missedDoses = Math.max(0, Math.min(missed, planned - taken));
        int left = Math.max(0, planned - taken - missedDoses);
        if (left > 0) {
            return w.plural("home_left", left);
        }
        return missedDoses > 0 ? w.plural("home_missed", missedDoses) : w.text("home_all_taken");
    }

    /**
     * "Next up: Paracetamol for Asha at 8:00 PM". Empty when there is nothing next; with no family
     * member yet it invites to add the first one.
     */
    public static String homeLine(Words w, boolean hasMembers, String medicine, String member,
            String time) {
        if (!hasMembers) {
            return w.text("home_add_first");
        }
        if (medicine == null || medicine.isEmpty()) {
            return "";
        }
        return w.text("home_next_line", medicine, member, time);
    }

    /** "2 of 4 taken"; empty when no dose is planned (no bar is drawn then either). */
    public static String homeProgress(Words w, int planned, int taken) {
        return homeProgress(w, planned, taken, 0);
    }

    /** As above, with " - 1 dose missed today" added when a dose was missed. */
    public static String homeProgress(Words w, int planned, int taken, int missed) {
        if (planned <= 0) {
            return "";
        }
        String text = w.text("home_progress", Math.min(taken, planned), planned);
        int missedDoses = Math.max(0, Math.min(missed, planned - taken));
        return missedDoses > 0 ? text + SEPARATOR + w.plural("home_missed", missedDoses) : text;
    }

    /** Share of the bar to fill, 0 to 100. */
    public static int percent(int planned, int taken) {
        if (planned <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(100, taken * 100 / planned));
    }

    // ---- Member ----

    public static String memberTitle(Words w, String name) {
        return w.text("member_title", name);
    }

    /**
     * "6 years - 3 visits - 2 vaccines due". Visits are always named; age and due vaccines are left
     * out when unknown or zero. An age is years, or months under 2 years.
     */
    public static String memberLine(Words w, String dob, String today, int visits, int due) {
        StringBuilder line = new StringBuilder();
        String age = age(w, dob, today);
        if (!age.isEmpty()) {
            line.append(age).append(SEPARATOR);
        }
        line.append(w.plural("visits_count", visits));
        if (due > 0) {
            line.append(SEPARATOR).append(w.plural("vaccines_due", due));
        }
        return line.toString();
    }

    /** Whole years; months under two years; days under one month; empty if unknown. */
    public static String age(Words w, String dob, String today) {
        ProfileText.Age age = ProfileText.age(dob, today);
        if (age == null) {
            return "";
        }
        int months = age.years * 12 + age.months;
        if (age.years >= 2) {
            return w.plural("age_years", age.years);
        }
        if (months > 0) {
            return w.plural("age_months", months);
        }
        return w.plural("age_days", age.days);
    }

    // ---- Other screens ----

    /** "For Asha - from the visit on 15 Dec 2026", or just "For Asha" without a visit. */
    public static String addMedicineLine(Words w, String member, String visitDate) {
        if (visitDate == null || visitDate.isEmpty()) {
            return w.text("add_med_line", member);
        }
        return w.text("add_med_line_visit", member, visitDate);
    }

    /** "2 active - next dose at 8:00 PM", or "No active reminders". */
    public static String remindersLine(Words w, int active, String nextTime) {
        if (active <= 0) {
            return w.text("reminders_none_active");
        }
        String count = w.plural("active_count", active);
        return nextTime == null || nextTime.isEmpty() ? count
                : count + SEPARATOR + w.text("next_dose_at", nextTime);
    }

    public static String emergencyLine(Words w) {
        return w.text("emergency_line");
    }
}
