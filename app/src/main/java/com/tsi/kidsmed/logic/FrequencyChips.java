package com.tsi.kidsmed.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Quick-select chips under the medicine name. They only fill the "frequency" and "days" fields
 * with what the doctor prescribed (the user chooses; the app proposes nothing). A chip can be
 * switched off again. The chip text is language dependent, so the labels are passed in.
 */
public final class FrequencyChips {
    public static final int ONCE_DAILY = 0;
    public static final int TWICE_DAILY = 1;
    public static final int AFTER_FOOD = 2;
    public static final int DAYS_5 = 3;
    public static final int DAYS_7 = 4;
    public static final int ONGOING = 5;
    public static final int COUNT = 6;

    private FrequencyChips() { }

    /** The two fields a chip changes. */
    public static final class Fields {
        public final String frequency;
        public final String days;

        public Fields(String frequency, String days) {
            this.frequency = frequency;
            this.days = days;
        }
    }

    private static List<String> parts(String frequency) {
        List<String> parts = new ArrayList<String>();
        for (String part : frequency.split(",")) {
            if (!part.trim().isEmpty()) {
                parts.add(part.trim());
            }
        }
        return parts;
    }

    private static String join(List<String> parts) {
        StringBuilder text = new StringBuilder();
        for (String part : parts) {
            text.append(text.length() == 0 ? "" : ", ").append(part);
        }
        return text.toString();
    }

    private static void remove(List<String> parts, String label) {
        for (int i = parts.size() - 1; i >= 0; i--) {
            if (parts.get(i).equalsIgnoreCase(label)) {
                parts.remove(i);
            }
        }
    }

    /** Whether a chip counts as selected for what is in the fields. */
    public static boolean isSelected(int chip, String frequency, String days, String[] labels) {
        String d = days.trim();
        switch (chip) {
            case DAYS_5:
                return d.equals("5");
            case DAYS_7:
                return d.equals("7");
            default:
                for (String part : parts(frequency)) {
                    if (part.equalsIgnoreCase(labels[chip])) {
                        return true;
                    }
                }
                return false;
        }
    }

    /**
     * The fields after a chip was switched on or off. Once and twice daily replace each other, a
     * number of days replaces the other number and clears "Ongoing", and "Ongoing" clears the days.
     */
    public static Fields toggle(int chip, boolean on, String frequency, String days,
            String[] labels) {
        List<String> parts = parts(frequency);
        String d = days.trim();
        switch (chip) {
            case ONCE_DAILY:
            case TWICE_DAILY:
                remove(parts, labels[ONCE_DAILY]);
                remove(parts, labels[TWICE_DAILY]);
                if (on) {
                    parts.add(0, labels[chip]);
                }
                break;
            case AFTER_FOOD:
                remove(parts, labels[AFTER_FOOD]);
                if (on) {
                    parts.add(labels[AFTER_FOOD]);
                }
                break;
            case DAYS_5:
            case DAYS_7:
                String value = chip == DAYS_5 ? "5" : "7";
                if (on) {
                    d = value;
                    remove(parts, labels[ONGOING]);
                } else if (d.equals(value)) {
                    d = "";
                }
                break;
            default:
                remove(parts, labels[ONGOING]);
                if (on) {
                    parts.add(labels[ONGOING]);
                    d = "";
                }
                break;
        }
        return new Fields(join(parts), d);
    }
}
