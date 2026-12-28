package com.tsi.kidsmed.logic;

import java.text.BreakIterator;

/** Short texts shown on a family member's card. */
public final class ProfileText {
    private ProfileText() { }

    public enum Greeting { MORNING, AFTERNOON, EVENING }

    /**
     * An age ready to be put into words: years with leftover months, or only months, or only
     * days.
     */
    public static final class Age {
        public final int years;
        public final int months;
        public final int days;

        private Age(int years, int months, int days) {
            this.years = years;
            this.months = months;
            this.days = days;
        }
    }

    /** Null for missing or future dates. */
    public static Age age(String dob, String today) {
        int[] born = Dates.parse(dob);
        int[] now = Dates.parse(today);
        if (born == null || now == null || dob.compareTo(today) > 0) {
            return null;
        }
        int months = (now[0] - born[0]) * 12 + now[1] - born[1] - (now[2] < born[2] ? 1 : 0);
        // Months matter for children only.
        if (months >= 18 * 12) {
            return new Age(months / 12, 0, 0);
        }
        if (months >= 24) {
            return new Age(months / 12, months % 12, 0);
        }
        if (months >= 1) {
            return new Age(0, months, 0);
        }
        int days = 0;
        while (days < 31 && Dates.addDays(dob, days).compareTo(today) < 0) {
            days++;
        }
        return new Age(0, 0, days);
    }

    /** Greeting for the hour of day (0-23). */
    public static Greeting greeting(int hour) {
        if (hour >= 5 && hour < 12) {
            return Greeting.MORNING;
        }
        return hour >= 12 && hour < 17 ? Greeting.AFTERNOON : Greeting.EVENING;
    }

    /** First character of the first and last words, without splitting combined characters. */
    public static String initials(String name) {
        String[] words = name == null ? new String[0] : name.trim().split("\\s+");
        if (words.length == 0 || words[0].isEmpty()) {
            return "?";
        }
        String result = firstCharacter(words[0]);
        if (words.length > 1) {
            result += firstCharacter(words[words.length - 1]);
        }
        return result.toUpperCase(java.util.Locale.ROOT);
    }

    private static String firstCharacter(String word) {
        BreakIterator characters = BreakIterator.getCharacterInstance();
        characters.setText(word);
        characters.first();
        return word.substring(0, characters.next());
    }
}
