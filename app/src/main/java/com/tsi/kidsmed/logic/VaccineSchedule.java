package com.tsi.kidsmed.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Decides which vaccination follow-ups are still pending, and whether they are overdue. */
public final class VaccineSchedule {

    public enum Status { OVERDUE, DUE_TODAY, UPCOMING }

    /** One recorded dose. */
    public static class Dose {
        public long id;
        public long childId;
        public String name = "";
        public int doseNumber = 1;
        public String dateGiven = "";
        public String nextDue = "";
    }

    private VaccineSchedule() { }

    /**
     * Doses whose next due date has not been satisfied by a later dose of the same vaccine for
     * the same child, ordered by due date (most overdue first).
     */
    public static <T extends Dose> List<T> pending(List<T> all) {
        List<T> result = new ArrayList<T>();
        for (T dose : all) {
            if (Dates.isValid(dose.nextDue) && !isFollowedUp(dose, all)) {
                result.add(dose);
            }
        }
        Collections.sort(result, new Comparator<T>() {
            @Override
            public int compare(T a, T b) {
                return a.nextDue.compareTo(b.nextDue);
            }
        });
        return result;
    }

    public static Status status(String nextDue, String today) {
        int order = nextDue.compareTo(today);
        if (order < 0) {
            return Status.OVERDUE;
        }
        return order == 0 ? Status.DUE_TODAY : Status.UPCOMING;
    }

    /** What the summary line has to say. */
    public static final class Summary {
        public enum State { NONE_RECORDED, OVERDUE, DUE_SOON, NOTHING_OVERDUE }

        public final State state;
        public final int count;

        private Summary(State state, int count) {
            this.state = state;
            this.count = count;
        }
    }

    /**
     * Pending follow-ups in one result. It describes only what has been recorded and never
     * claims that a child is healthy or fully vaccinated.
     */
    public static Summary summary(List<? extends Dose> all, String today, int soonDays) {
        List<Dose> pending = pending(new ArrayList<Dose>(all));
        int overdue = 0;
        int soon = 0;
        for (Dose dose : pending) {
            if (status(dose.nextDue, today) == Status.OVERDUE) {
                overdue++;
            } else if (dueSoon(dose.nextDue, today, soonDays)) {
                soon++;
            }
        }
        if (all.isEmpty()) {
            return new Summary(Summary.State.NONE_RECORDED, 0);
        }
        if (overdue > 0) {
            return new Summary(Summary.State.OVERDUE, overdue);
        }
        return soon > 0 ? new Summary(Summary.State.DUE_SOON, soon)
                : new Summary(Summary.State.NOTHING_OVERDUE, 0);
    }

    /** True when the date is today or within the given number of days. */
    public static boolean dueSoon(String nextDue, String today, int days) {
        return nextDue.compareTo(today) >= 0
                && nextDue.compareTo(Dates.addDays(today, days)) <= 0;
    }

    /** Followed up: the same vaccine was given later, or a higher dose on the same day. */
    private static boolean isFollowedUp(Dose dose, List<? extends Dose> all) {
        for (Dose other : all) {
            int order = other.dateGiven.compareTo(dose.dateGiven);
            if (other.childId == dose.childId && key(other.name).equals(key(dose.name))
                    && (order > 0 || (order == 0 && other.doseNumber > dose.doseNumber))) {
                return true;
            }
        }
        return false;
    }

    private static String key(String name) {
        return name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
