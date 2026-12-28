package com.tsi.kidsmed.logic;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Date helpers. Dates are stored as ISO text (yyyy-MM-dd) so that string order is date order,
 * and displayed as dd-MMM-yyyy. java.time is not used because it needs Android API 26.
 */
public final class Dates {
    private static final String ISO = "yyyy-MM-dd";
    private static final String DISPLAY = "dd-MMM-yyyy";

    private Dates() { }

    /** Builds an ISO date; month is 1-12. */
    public static String iso(int year, int month, int day) {
        return String.format(Locale.ROOT, "%04d-%02d-%02d", year, month, day);
    }

    /** True only for a real calendar date in exact yyyy-MM-dd form. */
    public static boolean isValid(String iso) {
        return parse(iso) != null;
    }

    /** Returns {year, month (1-12), day}, or null when the text is not a valid date. */
    public static int[] parse(String iso) {
        if (iso == null || !iso.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return null;
        }
        SimpleDateFormat format = utcFormat(ISO);
        format.setLenient(false);
        ParsePosition position = new ParsePosition(0);
        if (format.parse(iso, position) == null || position.getIndex() != iso.length()) {
            return null;
        }
        return new int[] {
                Integer.parseInt(iso.substring(0, 4)),
                Integer.parseInt(iso.substring(5, 7)),
                Integer.parseInt(iso.substring(8, 10))};
    }

    /** dd-MMM-yyyy for display; empty string for missing or invalid input. */
    public static String display(String iso) {
        return reformat(iso, DISPLAY);
    }

    /** Converts dd-MMM-yyyy back to ISO; empty string when blank or unreadable. */
    public static String fromDisplay(String text) {
        if (text == null) {
            return "";
        }
        SimpleDateFormat format = utcFormat(DISPLAY);
        format.setLenient(false);
        ParsePosition position = new ParsePosition(0);
        Date date = format.parse(text, position);
        return date == null || position.getIndex() != text.length()
                ? "" : utcFormat(ISO).format(date);
    }

    /** Month heading such as "December 2026". */
    public static String monthTitle(String iso) {
        return reformat(iso, "MMMM yyyy");
    }

    /** The date moved by the given number of days, or null for invalid input. */
    public static String addDays(String iso, int days) {
        int[] p = parse(iso);
        if (p == null) {
            return null;
        }
        Calendar c = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        c.clear();
        c.set(p[0], p[1] - 1, p[2]);
        c.add(Calendar.DAY_OF_MONTH, days);
        return iso(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    /** Today in the given time zone. */
    public static String today(long nowMillis, TimeZone zone) {
        Calendar c = new GregorianCalendar(zone, Locale.ROOT);
        c.setTimeInMillis(nowMillis);
        return iso(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    public static String today() {
        return today(System.currentTimeMillis(), TimeZone.getDefault());
    }

    private static String reformat(String iso, String pattern) {
        if (!isValid(iso)) {
            return "";
        }
        Date date = utcFormat(ISO).parse(iso, new ParsePosition(0));
        return utcFormat(pattern).format(date);
    }

    private static SimpleDateFormat utcFormat(String pattern) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.ENGLISH);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format;
    }
}
