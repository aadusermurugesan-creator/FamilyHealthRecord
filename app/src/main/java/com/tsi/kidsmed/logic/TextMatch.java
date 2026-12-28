package com.tsi.kidsmed.logic;

import java.util.Locale;

/** Case-insensitive matching for search and the "medicines to avoid" warning. */
public final class TextMatch {
    private TextMatch() { }

    /** True when every search word appears somewhere in the given fields. */
    public static boolean search(String query, String... fields) {
        StringBuilder all = new StringBuilder();
        for (String field : fields) {
            if (field != null) {
                all.append(field.toLowerCase(Locale.ROOT)).append('\n');
            }
        }
        String haystack = all.toString();
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (String word : needle.split("\\s+")) {
            if (!haystack.contains(word)) {
                return false;
            }
        }
        return true;
    }

    /**
     * True when a medicine name matches an avoid entry: equal, or one contains the other as
     * whole words ("Ibuprofen 100mg" matches "ibuprofen"). Punctuation is ignored.
     * A false result must never be presented to the user as "safe".
     */
    public static boolean matchesAvoid(String medicine, String avoid) {
        String a = normalise(medicine);
        String b = normalise(avoid);
        if (a.trim().isEmpty() || b.trim().isEmpty()) {
            return false;
        }
        return a.contains(b) || b.contains(a);
    }

    /** Lower case words separated and surrounded by single spaces. */
    private static String normalise(String text) {
        if (text == null) {
            return " ";
        }
        String words = text.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " ")
                // "Ibuprofen100mg" must still match "ibuprofen".
                .replaceAll("(?<=[\\p{L}\\p{M}])(?=\\p{N})|(?<=\\p{N})(?=\\p{L})", " ")
                .trim();
        return " " + words + " ";
    }
}
