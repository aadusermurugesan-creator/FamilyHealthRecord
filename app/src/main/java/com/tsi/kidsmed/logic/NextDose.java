package com.tsi.kidsmed.logic;

import java.util.List;

/**
 * Chooses the dose for the "Next dose" card on the home screen and splits the time to it into
 * parts that the UI turns into words ("in 2 h 15 min"). Nothing here proposes a dose or a time:
 * it only orders doses that the family already planned.
 */
public final class NextDose {
    /** A dose that is overdue by less than this is still the most urgent one. */
    public static final long LATE_WINDOW_MILLIS = 2L * 60 * 60 * 1000;

    /** How the time to a dose is expressed. */
    public static final int FUTURE = 0;
    public static final int NOW = 1;
    public static final int LATE = 2;

    private NextDose() { }

    /** One planned dose of today. */
    public static final class Slot {
        public final long at;
        public final boolean taken;

        public Slot(long at, boolean taken) {
            this.at = at;
            this.taken = taken;
        }
    }

    /** Doses not taken and late by more than the window: missed, and never to be called "left". */
    public static int missed(List<Slot> slots, long now) {
        int count = 0;
        for (Slot slot : slots) {
            if (!slot.taken && slot.at < now - LATE_WINDOW_MILLIS) {
                count++;
            }
        }
        return count;
    }

    /**
     * Index of the most urgent dose, or -1. That is the earliest dose that was not taken and is
     * either ahead or late by less than two hours. A dose that is long past is a missed dose; it
     * stays in the day's list but is not offered as "next".
     */
    public static int pick(List<Slot> slots, long now) {
        int best = -1;
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (slot.taken || slot.at < now - LATE_WINDOW_MILLIS) {
                continue;
            }
            if (best == -1 || slot.at < slots.get(best).at) {
                best = i;
            }
        }
        return best;
    }

    /**
     * {kind, hours, minutes}. Less than a minute either way is NOW; minutes are rounded down, so
     * "in 2 h 15 min" never promises more time than is left.
     */
    public static int[] parts(long doseAt, long now) {
        long delta = doseAt - now;
        long minutes = Math.abs(delta) / 60000;
        if (minutes == 0) {
            return new int[] {NOW, 0, 0};
        }
        return new int[] {delta > 0 ? FUTURE : LATE, (int) (minutes / 60), (int) (minutes % 60)};
    }
}
