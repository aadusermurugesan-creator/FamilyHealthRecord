package com.tsi.kidsmed.logic;

import java.util.ArrayList;
import java.util.List;

/** Turns a parsed medicine into the text for the medicine form's fields. */
public final class PrescriptionFill {

    /** The words used in the current language. {@code timesFormat} holds one %d. */
    public static final class Words {
        public final String once;
        public final String twice;
        public final String timesFormat;
        public final String bedtime;
        public final String asNeeded;
        public final String after;
        public final String before;
        public final String with;

        public Words(String once, String twice, String timesFormat, String bedtime,
                String asNeeded, String after, String before, String with) {
            this.once = once;
            this.twice = twice;
            this.timesFormat = timesFormat;
            this.bedtime = bedtime;
            this.asNeeded = asNeeded;
            this.after = after;
            this.before = before;
            this.with = with;
        }
    }

    /** The field values. {@code days} is empty when the prescription gives no duration. */
    public static final class Fields {
        public final String frequency;
        public final String days;

        Fields(String frequency, String days) {
            this.frequency = frequency;
            this.days = days;
        }
    }

    private PrescriptionFill() { }

    public static Fields fields(PrescriptionParser.Item item, Words words) {
        List<String> parts = new ArrayList<String>();
        switch (item.timesPerDay) {
            case PrescriptionParser.FREQ_UNKNOWN:
                break;
            case PrescriptionParser.FREQ_BEDTIME:
                parts.add(words.bedtime);
                break;
            case PrescriptionParser.FREQ_AS_NEEDED:
                parts.add(words.asNeeded);
                break;
            case 1:
                parts.add(words.once);
                break;
            case 2:
                parts.add(words.twice);
                break;
            default:
                parts.add(String.format(words.timesFormat, item.timesPerDay));
                break;
        }
        if (item.food == PrescriptionParser.FOOD_AFTER) {
            parts.add(words.after);
        } else if (item.food == PrescriptionParser.FOOD_BEFORE) {
            parts.add(words.before);
        } else if (item.food == PrescriptionParser.FOOD_WITH) {
            parts.add(words.with);
        }
        StringBuilder frequency = new StringBuilder();
        for (String part : parts) {
            frequency.append(frequency.length() == 0 ? "" : ", ").append(part);
        }
        return new Fields(frequency.toString(), item.days > 0 ? String.valueOf(item.days) : "");
    }
}
