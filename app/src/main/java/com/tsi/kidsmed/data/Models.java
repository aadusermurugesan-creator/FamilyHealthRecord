package com.tsi.kidsmed.data;

import com.tsi.kidsmed.logic.MonthGrouper;
import com.tsi.kidsmed.logic.VaccineSchedule;

/** Plain data holders, one per table. */
public final class Models {
    private Models() { }

    public static class Child {
        public long id;
        public String name = "", dob = "", gender = "", bloodGroup = "", height = "",
                weight = "", allergies = "", history = "";
        /** Empty when not set. */
        public String relationship = "";
        /** Typed for the emergency card, in addition to the active reminders. */
        public String currentMedicines = "";
        /** Optional insurance details; empty when not recorded. */
        public String insProvider = "", insPolicy = "", insHolder = "", insValidTill = "",
                insHelpline = "", insNotes = "";

        public boolean hasInsurance() {
            return !insProvider.isEmpty() || !insPolicy.isEmpty() || !insHolder.isEmpty()
                    || !insValidTill.isEmpty() || !insHelpline.isEmpty() || !insNotes.isEmpty();
        }
    }

    public static class Avoid {
        public long id, childId;
        public String name = "", reason = "";
    }

    public static class Visit implements MonthGrouper.Dated {
        public long id, childId;
        public String date = "", hospital = "", doctor = "", symptoms = "", treatment = "";
        /** Filled by list queries so that search can match medicine names. */
        public String medicineNames = "";

        @Override
        public String date() {
            return date;
        }
    }

    public static class Medicine {
        public long id, visitId;
        public String name = "", type = "", dose = "", frequency = "", days = "", notes = "";
        /** What the doctor said the medicine is for. */
        public String purpose = "";
        /** Optional note in Tamil (or any language) kept beside the purpose. */
        public String tamilNote = "";
        public boolean bought;
        /** Filled by the history query. */
        public String visitDate = "", doctor = "";
        public long childId;
    }

    public static class Purchase {
        public long id, visitId;
        public String date = "", note = "";
    }

    public static class Vaccination extends VaccineSchedule.Dose {
        public String notes = "";
        public String childName = "";
    }

    /** An uploaded document: lab report, scan, prescription, bill or other. */
    public static class Record {
        public long id, childId, visitId;
        public String type = "", title = "", date = "", description = "";
    }

    /** Emergency contact of one family member. */
    public static class Contact {
        public long id, childId;
        public String name = "", phone = "";
    }

    /** A medicine reminder, exactly as the user entered it. */
    public static class Reminder {
        public long id, childId, medicineId;
        public String medicine = "", dose = "", times = "", food = "", start = "", end = "";
        /** A paused reminder is kept but arms no alarm and shows no dose. */
        public boolean paused;
        /** Filled by the queries. */
        public String childName = "";
    }

    public static class Photo {
        public long id, ownerId;
        public String ownerType = "";
        public String file = "";
    }
}
