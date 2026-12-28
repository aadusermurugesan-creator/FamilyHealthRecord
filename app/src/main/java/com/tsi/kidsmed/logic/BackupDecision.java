package com.tsi.kidsmed.logic;

/** Whether an automatic backup may replace the backup file now. */
public enum BackupDecision {
    WRITE, NOT_SET_UP, PAUSED, NOTHING_TO_SAVE, UP_TO_DATE;

    /**
     * @param paused set when a restore was started, until the user asks for a backup again
     * @param members family members in the database; none means an empty or new install, which
     *        must never replace an earlier backup
     * @param changes counts changes to the data; saved is its value at the last good backup
     * @param asked the user tapped "Back up now"
     */
    public static BackupDecision of(boolean setUp, boolean paused, int members, long changes,
            long saved, boolean asked) {
        if (!setUp) {
            return NOT_SET_UP;
        }
        if (members <= 0) {
            return NOTHING_TO_SAVE;
        }
        if (asked) {
            return WRITE;
        }
        if (paused) {
            return PAUSED;
        }
        return changes == saved ? UP_TO_DATE : WRITE;
    }
}
