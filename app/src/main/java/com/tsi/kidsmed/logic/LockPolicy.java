package com.tsi.kidsmed.logic;

/** PIN format and the growing wait after wrong tries. Times are since-boot milliseconds. */
public final class LockPolicy {
    public static final int MIN_PIN = 4;
    public static final int MAX_PIN = 6;
    private static final long SECOND = 1000;

    private LockPolicy() { }

    public static boolean isPin(String text) {
        return text != null && text.matches("[0-9]{" + MIN_PIN + "," + MAX_PIN + "}");
    }

    /** Wait required after the given number of wrong tries in a row. */
    public static long delayMillis(int failures) {
        if (failures < 5) {
            return 0;
        }
        switch (failures) {
            case 5:
                return 30 * SECOND;
            case 6:
                return 60 * SECOND;
            case 7:
                return 5 * 60 * SECOND;
            case 8:
                return 15 * 60 * SECOND;
            default:
                return 60 * 60 * SECOND;
        }
    }

    /**
     * Where the current wait started. The since-boot clock restarts after a reboot; the wait then
     * starts again, so restarting the phone does not skip it.
     */
    public static long waitStart(long storedStart, long now) {
        return now < storedStart ? now : storedStart;
    }

    public static long remainingMillis(int failures, long storedStart, long now) {
        return Math.max(0, delayMillis(failures) - (now - waitStart(storedStart, now)));
    }
}
