package com.tsi.kidsmed.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * The database schema as plain SQL, so that creation and migration can be tested off-device.
  * Version 1 is app 1.0 and 1.1; 2 is app 2.0; 3 is app 3.0; 4 is app 4.0; 5 is app 5.0 and 5.1; 6 is app 5.2; 7 is app 6.1 (optional insurance details).
 * Migrations never drop data. The table named "child" holds family members of any age.
 */
public final class Schema {
    public static final int VERSION = 7;

    private static final String ID = "id INTEGER PRIMARY KEY AUTOINCREMENT, ";
    private static final String CHILD_REF =
            "child_id INTEGER NOT NULL REFERENCES child(id) ON DELETE CASCADE, ";
    private static final String VISIT_REF =
            "visit_id INTEGER NOT NULL REFERENCES visit(id) ON DELETE CASCADE, ";

    private Schema() { }

    private static String[] version1() {
        return new String[] {
            "CREATE TABLE child(" + ID + "name TEXT, dob TEXT, gender TEXT, blood TEXT, height TEXT, weight TEXT, allergies TEXT, history TEXT)",
            "CREATE TABLE avoid(" + ID + CHILD_REF + "name TEXT, reason TEXT)",
            "CREATE TABLE visit(" + ID + CHILD_REF + "date TEXT, hospital TEXT, doctor TEXT, symptoms TEXT, treatment TEXT)",
            "CREATE TABLE medicine(" + ID + VISIT_REF + "name TEXT, type TEXT, dose TEXT, frequency TEXT, days TEXT, notes TEXT, bought INTEGER NOT NULL DEFAULT 0)",
            "CREATE TABLE purchase(" + ID + VISIT_REF + "date TEXT, note TEXT)",
            "CREATE TABLE vaccination(" + ID + CHILD_REF + "name TEXT, dose INTEGER, given TEXT, due TEXT, notes TEXT)",
            "CREATE TABLE photo(" + ID + "owner_type TEXT, owner_id INTEGER, file TEXT)",
            "CREATE INDEX photo_owner ON photo(owner_type, owner_id)"};
    }

    private static String[] version2() {
        return new String[] {
            "ALTER TABLE medicine ADD COLUMN purpose TEXT NOT NULL DEFAULT ''",
            // visit_id 0 means "not linked to a visit".
            "CREATE TABLE record(" + ID + CHILD_REF + "visit_id INTEGER NOT NULL DEFAULT 0, type TEXT, title TEXT, date TEXT, description TEXT)"};
    }

    private static String[] version3() {
        return new String[] {
            // Empty means "not set": existing profiles are not guessed at.
            "ALTER TABLE child ADD COLUMN relationship TEXT NOT NULL DEFAULT ''",
            "UPDATE child SET gender='Female' WHERE gender='Girl'",
            "UPDATE child SET gender='Male' WHERE gender='Boy'"};
    }

    private static String[] version4() {
        return new String[] {
            "ALTER TABLE child ADD COLUMN current_medicines TEXT NOT NULL DEFAULT ''",
            "CREATE TABLE contact(" + ID + CHILD_REF + "name TEXT, phone TEXT)",
            // medicine_id 0 means "not created from a prescribed medicine".
            "CREATE TABLE reminder(" + ID + CHILD_REF + "medicine_id INTEGER NOT NULL DEFAULT 0, medicine TEXT, dose TEXT, times TEXT, food TEXT, start_date TEXT, end_date TEXT)",
            "CREATE TABLE intake(" + ID + "reminder_id INTEGER NOT NULL REFERENCES reminder(id) ON DELETE CASCADE, date TEXT, time TEXT)",
            "CREATE UNIQUE INDEX intake_once ON intake(reminder_id, date, time)"};
    }

    private static String[] version5() {
        return new String[] {
            "ALTER TABLE medicine ADD COLUMN tamil_note TEXT NOT NULL DEFAULT ''"};
    }

    private static String[] version6() {
        return new String[] {
            // 1 means paused: the reminder is kept, but no alarm is armed and no dose is shown.
            "ALTER TABLE reminder ADD COLUMN paused INTEGER NOT NULL DEFAULT 0"};
    }

    private static String[] version7() {
        return new String[] {
            // All optional: an empty value means "not recorded".
            "ALTER TABLE child ADD COLUMN ins_provider TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE child ADD COLUMN ins_policy TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE child ADD COLUMN ins_holder TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE child ADD COLUMN ins_valid TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE child ADD COLUMN ins_helpline TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE child ADD COLUMN ins_notes TEXT NOT NULL DEFAULT ''"};
    }

    /** Statements that build an empty database of the current version. */
    public static List<String> create() {
        List<String> statements = new ArrayList<String>();
        for (String statement : version1()) {
            statements.add(statement);
        }
        statements.addAll(upgrade(1));
        return statements;
    }

    /** Statements that bring a database of the given version up to the current one. */
    public static List<String> upgrade(int fromVersion) {
        List<String> statements = new ArrayList<String>();
        if (fromVersion < 2) {
            for (String statement : version2()) {
                statements.add(statement);
            }
        }
        if (fromVersion < 3) {
            for (String statement : version3()) {
                statements.add(statement);
            }
        }
        if (fromVersion < 4) {
            for (String statement : version4()) {
                            statements.add(statement);
            }
        }
        if (fromVersion < 5) {
            for (String statement : version5()) {
                statements.add(statement);
            }
        }
        if (fromVersion < 6) {
            for (String statement : version6()) {
                statements.add(statement);
            }
        }
        if (fromVersion < 7) {
            for (String statement : version7()) {
                statements.add(statement);
            }
        }
        return statements;
    }

    /** Every table of a version with its columns; restore rejects a backup lacking any. */
    public static String[][] tables(int version) {
        List<String[]> tables = new ArrayList<String[]>();
        tables.add(new String[] {"child",
                "id,name,dob,gender,blood,height,weight,allergies,history"
                        + (version >= 3 ? ",relationship" : "")
                        + (version >= 4 ? ",current_medicines" : "")
                        + (version >= 7
                                ? ",ins_provider,ins_policy,ins_holder,ins_valid,ins_helpline,ins_notes"
                                : "")});
        tables.add(new String[] {"avoid", "id,child_id,name,reason"});
        tables.add(new String[] {
                "visit", "id,child_id,date,hospital,doctor,symptoms,treatment"});
        tables.add(new String[] {"medicine",
                "id,visit_id,name,type,dose,frequency,days,notes,bought"
                        + (version >= 2 ? ",purpose" : "")
                        + (version >= 5 ? ",tamil_note" : "")});
        tables.add(new String[] {"purchase", "id,visit_id,date,note"});
        tables.add(new String[] {"vaccination", "id,child_id,name,dose,given,due,notes"});
        tables.add(new String[] {"photo", "id,owner_type,owner_id,file"});
        if (version >= 2) {
            tables.add(new String[] {
                    "record", "id,child_id,visit_id,type,title,date,description"});
        }
        if (version >= 4) {
            tables.add(new String[] {"contact", "id,child_id,name,phone"});
            tables.add(new String[] {"reminder",
                    "id,child_id,medicine_id,medicine,dose,times,food,start_date,end_date"
                            + (version >= 6 ? ",paused" : "")});
            tables.add(new String[] {"intake", "id,reminder_id,date,time"});
        }
        return tables.toArray(new String[tables.size()][]);
    }
}
