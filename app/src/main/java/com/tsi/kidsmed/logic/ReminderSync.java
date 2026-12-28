package com.tsi.kidsmed.logic;

/**
 * A reminder made from a prescribed medicine copies its name and dose. When the medicine is
 * edited, the reminder follows, unless the user changed that value in the reminder itself.
 */
public final class ReminderSync {
    private ReminderSync() { }

    /** The value the reminder should have after the medicine changed from old to updated. */
    public static String follow(String reminderValue, String oldValue, String updated) {
        return reminderValue.trim().equals(oldValue.trim()) ? updated : reminderValue;
    }
}
