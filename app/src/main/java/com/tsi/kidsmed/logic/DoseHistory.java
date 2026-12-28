package com.tsi.kidsmed.logic;

import java.util.List;

/**
 * Counts for one day of dose history. A dose is "pending" until it is more than two hours late
 * (the same window the Home screen uses), then it is "missed" unless it was marked taken.
 * Pending doses are not counted against the family.
 */
public final class DoseHistory {
    /** How many days back the history screen looks, including today. */
    public static final int DAYS = 14;

    private DoseHistory() { }

    /** One day's totals. */
    public static final class Day {
        public final String date;
        public final int planned;
        public final int taken;
        public final int missed;
        public final int pending;

        Day(String date, int planned, int taken, int missed, int pending) {
            this.date = date;
            this.planned = planned;
            this.taken = taken;
            this.missed = missed;
            this.pending = pending;
        }
    }

    public static Day day(String date, List<NextDose.Slot> slots, long now) {
        int taken = 0;
        int missed = 0;
        int pending = 0;
        for (NextDose.Slot slot : slots) {
            if (slot.taken) {
                taken++;
            } else if (slot.at < now - NextDose.LATE_WINDOW_MILLIS) {
                missed++;
            } else {
                pending++;
            }
        }
        return new Day(date, slots.size(), taken, missed, pending);
    }

    /** Whole percent, rounded down; 0 when nothing was due. */
    public static int percent(int taken, int due) {
        return due <= 0 ? 0 : Math.min(100, taken * 100 / due);
    }

    /** {taken, due}: doses that were taken, and doses that were taken or missed. */
    public static int[] totals(List<Day> days) {
        int taken = 0;
        int due = 0;
        for (Day d : days) {
            taken += d.taken;
            due += d.taken + d.missed;
        }
        return new int[] {taken, due};
    }
}
