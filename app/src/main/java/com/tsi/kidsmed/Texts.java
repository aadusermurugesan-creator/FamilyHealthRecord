package com.tsi.kidsmed;

import android.content.Context;

import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.Failure;
import com.tsi.kidsmed.logic.ProfileText;
import com.tsi.kidsmed.logic.VaccineSchedule;
import com.tsi.kidsmed.logic.Validator;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Turns stored values and logic results into words in the language of the given context.
 * Stored data stays language-neutral (the English words used since version 1).
 */
public final class Texts {
    private Texts() { }

    /** The label of a fixed choice; anything else was typed by the user and is shown as is. */
    public static String value(Context context, String stored) {
        int id;
        switch (stored) {
            case "Tablet": id = R.string.value_tablet; break;
            case "Syrup": id = R.string.value_syrup; break;
            case "Drops": id = R.string.value_drops; break;
            case "Injection": id = R.string.value_injection; break;
            case "Other": id = R.string.value_other; break;
            case "Female": id = R.string.value_female; break;
            case "Male": id = R.string.value_male; break;
            case "Not stated": id = R.string.value_not_stated; break;
            case "Not set": id = R.string.value_not_set; break;
            case "Self": id = R.string.value_self; break;
            case "Spouse": id = R.string.value_spouse; break;
            case "Son": id = R.string.value_son; break;
            case "Daughter": id = R.string.value_daughter; break;
            case "Father": id = R.string.value_father; break;
            case "Mother": id = R.string.value_mother; break;
            case "Brother": id = R.string.value_brother; break;
            case "Sister": id = R.string.value_sister; break;
            case "Grandparent": id = R.string.value_grandparent; break;
            case "Unknown": id = R.string.value_unknown; break;
            case "Lab report": id = R.string.value_lab_report; break;
            case "Scan": id = R.string.value_scan; break;
            case "Prescription": id = R.string.value_prescription; break;
            case "Bill": id = R.string.value_bill; break;
            case "Vaccination": id = R.string.value_vaccination_type; break;
            default: return stored;
        }
        return context.getString(id);
    }

    /** A record saved without a title carries its document type as the title. */
    public static String recordTitle(Context context, String title, String type) {
        return title.equals(type) ? value(context, type) : title;
    }

    public static String age(Context context, String dob, String today) {
        ProfileText.Age age = ProfileText.age(dob, today);
        if (age == null) {
            return "";
        }
        if (age.years > 0) {
            String years = plural(context, R.plurals.age_years, age.years);
            return age.months == 0 ? years
                    : years + " " + plural(context, R.plurals.age_months, age.months);
        }
        return age.months > 0 ? plural(context, R.plurals.age_months, age.months)
                : plural(context, R.plurals.age_days, age.days);
    }

    /** "Mother - 62 years"; either part may be missing. */
    public static String subtitle(Context context, String relationship, String dob,
            String today) {
        String age = age(context, dob, today);
        if (relationship.isEmpty()) {
            return age;
        }
        String relation = value(context, relationship);
        return age.isEmpty() ? relation : relation + " - " + age;
    }

    public static String greeting(Context context, int hour) {
        ProfileText.Greeting greeting = ProfileText.greeting(hour);
        return context.getString(greeting == ProfileText.Greeting.MORNING ? R.string.greet_morning
                : greeting == ProfileText.Greeting.AFTERNOON ? R.string.greet_afternoon
                : R.string.greet_evening);
    }

    public static String vaccineSummary(Context context,
            List<? extends VaccineSchedule.Dose> all, String today, int soonDays) {
        VaccineSchedule.Summary summary = VaccineSchedule.summary(all, today, soonDays);
        switch (summary.state) {
            case NONE_RECORDED:
                return context.getString(R.string.summary_none);
            case OVERDUE:
                return plural(context, R.plurals.summary_overdue, summary.count);
            case DUE_SOON:
                return context.getString(R.string.summary_soon, summary.count, soonDays);
            default:
                return context.getString(R.string.summary_clear);
        }
    }

    /** Month heading in the language of the screen, such as "December 2026". */
    public static String monthTitle(Context context, String iso) {
        if (!Dates.isValid(iso)) {
            return "";
        }
        Locale locale = context.getResources().getConfiguration().locale;
        if (!"ta".equals(locale.getLanguage())) {
            return Dates.monthTitle(iso);
        }
        SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        SimpleDateFormat out = new SimpleDateFormat("MMMM yyyy", locale);
        in.setTimeZone(TimeZone.getTimeZone("UTC"));
        out.setTimeZone(TimeZone.getTimeZone("UTC"));
        Date date = in.parse(iso, new ParsePosition(0));
        return out.format(date);
    }

    /** The message for a validation problem, or null when there is none. */
    public static String problem(Context context, Validator.Problem problem) {
        if (problem == null) {
            return null;
        }
        String label = problem.label == 0 ? "" : context.getString(problem.label);
        switch (problem.kind) {
            case REQUIRED: return context.getString(R.string.v_required, label);
            case NOT_A_DATE: return context.getString(R.string.v_not_date, label);
            case IN_FUTURE: return context.getString(R.string.v_future, label);
            case BEFORE_BIRTH: return context.getString(R.string.v_before_birth, label);
            case DUE_NOT_A_DATE: return context.getString(R.string.v_due_invalid);
            case DUE_NOT_AFTER_GIVEN: return context.getString(R.string.v_due_after);
            case NOT_A_NUMBER: return context.getString(R.string.v_number, label, problem.max);
            default: return context.getString(R.string.v_whole, label, problem.max);
        }
    }

    public static String reason(Context context, Failure.Reason reason) {
        String name = "fail_" + reason.name().toLowerCase(Locale.ROOT);
        int id = context.getResources()
                .getIdentifier(name, "string", context.getPackageName());
        return id == 0 ? reason.name() : context.getString(id);
    }

    /** Our own failures are translated; messages from the system are passed through. */
    public static String error(Context context, Throwable e) {
        if (e instanceof Failure) {
            return reason(context, ((Failure) e).reason);
        }
        return e.getMessage() == null ? "" : e.getMessage();
    }

    public static String plural(Context context, int id, int count) {
        return context.getResources().getQuantityString(id, count, count);
    }

    /** A stored "HH:mm" time in the clock style of the phone (12 or 24 hour). */
    public static String time(Context context, String stored) {
        return com.tsi.kidsmed.logic.MedicinePlanner.display(stored,
                android.text.format.DateFormat.is24HourFormat(context));
    }

    /** "in 2 h 15 min", "Due now" or "10 min late", from {@link com.tsi.kidsmed.logic.NextDose#parts}. */
    public static String countdown(Context context, int[] parts) {
        int hours = parts[1];
        int minutes = parts[2];
        switch (parts[0]) {
            case com.tsi.kidsmed.logic.NextDose.NOW:
                return context.getString(R.string.countdown_now);
            case com.tsi.kidsmed.logic.NextDose.FUTURE:
                if (hours == 0) {
                    return context.getString(R.string.countdown_min, minutes);
                }
                return minutes == 0 ? context.getString(R.string.countdown_h, hours)
                        : context.getString(R.string.countdown_h_min, hours, minutes);
            default:
                if (hours == 0) {
                    return context.getString(R.string.late_min, minutes);
                }
                return minutes == 0 ? context.getString(R.string.late_h, hours)
                        : context.getString(R.string.late_h_min, hours, minutes);
        }
    }

    /** "Day 3 of 5" for a reminder course; empty when the dates are not valid. */
    public static String courseDay(Context context, String start, String end, String today) {
        int[] progress = com.tsi.kidsmed.logic.MedicinePlanner.progress(start, end, today);
        if (progress == null) {
            return "";
        }
        if (progress[0] == 0) {
            return context.getString(R.string.course_not_started);
        }
        return context.getString(R.string.course_day, progress[0], progress[1]);
    }
}
