package com.tsi.kidsmed.logic;

/**
 * Form validation. Each method returns null when valid, otherwise what is wrong; the screens put
 * it into words. A label is whatever number the caller uses to name the field.
 */
public final class Validator {
    public enum Kind {
        REQUIRED, NOT_A_DATE, IN_FUTURE, BEFORE_BIRTH, DUE_NOT_A_DATE, DUE_NOT_AFTER_GIVEN,
        NOT_A_NUMBER, NOT_A_WHOLE_NUMBER
    }

    /** One thing wrong with one field. */
    public static final class Problem {
        public final Kind kind;
        public final int label;
        public final int max;

        private Problem(Kind kind, int label, int max) {
            this.kind = kind;
            this.label = label;
            this.max = max;
        }
    }

    private Validator() { }

    public static Problem required(String value, int label) {
        return value == null || value.trim().isEmpty()
                ? new Problem(Kind.REQUIRED, label, 0) : null;
    }

    /** A date that has already happened: required, real, not in the future, not before birth. */
    public static Problem pastDate(String iso, int label, String today, String dob) {
        if (iso == null || iso.isEmpty()) {
            return new Problem(Kind.REQUIRED, label, 0);
        }
        if (!Dates.isValid(iso)) {
            return new Problem(Kind.NOT_A_DATE, label, 0);
        }
        if (iso.compareTo(today) > 0) {
            return new Problem(Kind.IN_FUTURE, label, 0);
        }
        if (dob != null && !dob.isEmpty() && iso.compareTo(dob) < 0) {
            return new Problem(Kind.BEFORE_BIRTH, label, 0);
        }
        return null;
    }

    /** Optional next due date; when set it must be after the date given. */
    public static Problem nextDue(String nextDue, String dateGiven) {
        if (nextDue == null || nextDue.isEmpty()) {
            return null;
        }
        if (!Dates.isValid(nextDue)) {
            return new Problem(Kind.DUE_NOT_A_DATE, 0, 0);
        }
        return nextDue.compareTo(dateGiven) <= 0
                ? new Problem(Kind.DUE_NOT_AFTER_GIVEN, 0, 0) : null;
    }

    /** Optional positive number up to max (height, weight). */
    public static Problem optionalNumber(String value, int label, double max) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String text = value.trim();
        if (text.matches("\\d{1,4}(\\.\\d{1,2})?")) {
            double number = Double.parseDouble(text);
            if (number > 0 && number <= max) {
                return null;
            }
        }
        return new Problem(Kind.NOT_A_NUMBER, label, (int) max);
    }

    /** Optional whole number from 1 to max; empty is allowed. */
    public static Problem optionalWhole(String value, int label, int max) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String text = value.trim();
        if (text.matches("\\d{1,6}")) {
            int number = Integer.parseInt(text);
            if (number >= 1 && number <= max) {
                return null;
            }
        }
        return new Problem(Kind.NOT_A_WHOLE_NUMBER, label, max);
    }

    /** Returns the first problem. */
    public static Problem first(Problem... problems) {
        for (Problem problem : problems) {
            if (problem != null) {
                return problem;
            }
        }
        return null;
    }
}
