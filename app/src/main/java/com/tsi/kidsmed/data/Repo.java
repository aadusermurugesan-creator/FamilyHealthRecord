package com.tsi.kidsmed.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.tsi.kidsmed.data.Models.Avoid;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Contact;
import com.tsi.kidsmed.data.Models.Medicine;
import com.tsi.kidsmed.data.Models.Photo;
import com.tsi.kidsmed.data.Models.Purchase;
import com.tsi.kidsmed.data.Models.Record;
import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.data.Models.Vaccination;
import com.tsi.kidsmed.data.Models.Visit;

import java.util.ArrayList;
import java.util.List;

/** All database access. Every query is parameterised. */
public final class Repo {
    public static final String PRESCRIPTION = "prescription";
    public static final String PURCHASE = "purchase";
    public static final String VACCINATION = "vaccination";
    public static final String RECORD = "record";

    private final Context context;

    public Repo(Context context) {
        this.context = context.getApplicationContext();
    }

    /** Maps the current cursor row to an object. */
    private interface Row<T> {
        T read(Cursor c);
    }

    private <T> List<T> query(Row<T> row, String sql, Object... args) {
        String[] bound = new String[args.length];
        for (int i = 0; i < args.length; i++) {
            bound[i] = String.valueOf(args[i]);
        }
        synchronized (Db.LOCK) {
            Cursor c = Db.open(context).rawQuery(sql, bound);
            try {
                List<T> result = new ArrayList<T>();
                while (c.moveToNext()) {
                    result.add(row.read(c));
                }
                return result;
            } finally {
                c.close();
            }
        }
    }

    private static <T> T firstOrNull(List<T> list) {
        return list.isEmpty() ? null : list.get(0);
    }

    private static String text(Cursor c, String column) {
        String value = c.getString(c.getColumnIndexOrThrow(column));
        return value == null ? "" : value;
    }

    private static long number(Cursor c, String column) {
        return c.getLong(c.getColumnIndexOrThrow(column));
    }

    /** Inserts when id is 0, otherwise updates. Returns the row id. */
    private long save(String table, long id, ContentValues values) {
        synchronized (Db.LOCK) {
            SQLiteDatabase db = Db.open(context);
            AutoBackup.changed(context);
            if (id == 0) {
                return db.insertOrThrow(table, null, values);
            }
            db.update(table, values, "id=?", new String[] {String.valueOf(id)});
            return id;
        }
    }

    // ---- Children ----

    private static final Row<Child> CHILD = new Row<Child>() {
        @Override
        public Child read(Cursor c) {
            Child x = new Child();
            x.id = number(c, "id");
            x.name = text(c, "name");
            x.dob = text(c, "dob");
            x.gender = text(c, "gender");
            x.bloodGroup = text(c, "blood");
            x.height = text(c, "height");
            x.weight = text(c, "weight");
            x.allergies = text(c, "allergies");
            x.history = text(c, "history");
            x.relationship = text(c, "relationship");
            x.currentMedicines = text(c, "current_medicines");
            x.insProvider = text(c, "ins_provider");
            x.insPolicy = text(c, "ins_policy");
            x.insHolder = text(c, "ins_holder");
            x.insValidTill = text(c, "ins_valid");
            x.insHelpline = text(c, "ins_helpline");
            x.insNotes = text(c, "ins_notes");
            return x;
        }
    };

    public List<Child> children() {
        return query(CHILD, "SELECT * FROM child ORDER BY name COLLATE NOCASE");
    }

    public Child child(long id) {
        return firstOrNull(query(CHILD, "SELECT * FROM child WHERE id=?", id));
    }

    public long save(Child x) {
        ContentValues v = new ContentValues();
        v.put("name", x.name);
        v.put("dob", x.dob);
        v.put("gender", x.gender);
        v.put("blood", x.bloodGroup);
        v.put("height", x.height);
        v.put("weight", x.weight);
        v.put("allergies", x.allergies);
        v.put("history", x.history);
        v.put("relationship", x.relationship);
        v.put("current_medicines", x.currentMedicines);
        v.put("ins_provider", x.insProvider);
        v.put("ins_policy", x.insPolicy);
        v.put("ins_holder", x.insHolder);
        v.put("ins_valid", x.insValidTill);
        v.put("ins_helpline", x.insHelpline);
        v.put("ins_notes", x.insNotes);
        return x.id = save("child", x.id, v);
    }

    public void deleteChild(long id) {
        synchronized (Db.LOCK) {
            for (Record record : records(id)) {
                deleteRecord(record.id);
            }
            for (Visit visit : visits(id)) {
                deleteVisit(visit.id);
            }
            for (Vaccination vaccination : vaccinations(id)) {
                deleteVaccination(vaccination.id);
            }
            delete("child", id);
        }
    }

    // ---- Medicines to avoid ----

    private static final Row<Avoid> AVOID = new Row<Avoid>() {
        @Override
        public Avoid read(Cursor c) {
            Avoid x = new Avoid();
            x.id = number(c, "id");
            x.childId = number(c, "child_id");
            x.name = text(c, "name");
            x.reason = text(c, "reason");
            return x;
        }
    };

    public List<Avoid> avoidList(long childId) {
        return query(AVOID, "SELECT * FROM avoid WHERE child_id=? ORDER BY name COLLATE NOCASE",
                childId);
    }

    public Avoid avoid(long id) {
        return firstOrNull(query(AVOID, "SELECT * FROM avoid WHERE id=?", id));
    }

    public void save(Avoid x) {
        ContentValues v = new ContentValues();
        v.put("child_id", x.childId);
        v.put("name", x.name);
        v.put("reason", x.reason);
        x.id = save("avoid", x.id, v);
    }

    public void deleteAvoid(long id) {
        delete("avoid", id);
    }

    // ---- Visits ----

    private static final Row<Visit> VISIT = new Row<Visit>() {
        @Override
        public Visit read(Cursor c) {
            Visit x = new Visit();
            x.id = number(c, "id");
            x.childId = number(c, "child_id");
            x.date = text(c, "date");
            x.hospital = text(c, "hospital");
            x.doctor = text(c, "doctor");
            x.symptoms = text(c, "symptoms");
            x.treatment = text(c, "treatment");
            x.medicineNames = text(c, "medicines");
            return x;
        }
    };

    private static final String VISIT_SELECT = "SELECT v.*, (SELECT group_concat(name, ', ') FROM medicine m WHERE m.visit_id=v.id) AS medicines FROM visit v ";

    public List<Visit> visits(long childId) {
        return query(VISIT, VISIT_SELECT + "WHERE v.child_id=? ORDER BY v.date DESC, v.id DESC",
                childId);
    }

    public Visit visit(long id) {
        return firstOrNull(query(VISIT, VISIT_SELECT + "WHERE v.id=?", id));
    }

    public long save(Visit x) {
        ContentValues v = new ContentValues();
        v.put("child_id", x.childId);
        v.put("date", x.date);
        v.put("hospital", x.hospital);
        v.put("doctor", x.doctor);
        v.put("symptoms", x.symptoms);
        v.put("treatment", x.treatment);
        return x.id = save("visit", x.id, v);
    }

    public void deleteVisit(long id) {
        synchronized (Db.LOCK) {
            for (Purchase purchase : purchases(id)) {
                deletePurchase(purchase.id);
            }
            deletePhotos(PRESCRIPTION, id);
            // Reminders made from this visit's medicines go with them.
            Db.open(context).delete("reminder",
                    "medicine_id IN (SELECT id FROM medicine WHERE visit_id=?)",
                    new String[] {String.valueOf(id)});
            // Documents stay; they only lose their link to the deleted visit.
            ContentValues unlink = new ContentValues();
            unlink.put("visit_id", 0);
            Db.open(context).update("record", unlink, "visit_id=?",
                    new String[] {String.valueOf(id)});
            delete("visit", id);
        }
    }

    // ---- Medicines ----

    private static final Row<Medicine> MEDICINE = new Row<Medicine>() {
        @Override
        public Medicine read(Cursor c) {
            Medicine x = new Medicine();
            x.id = number(c, "id");
            x.visitId = number(c, "visit_id");
            x.name = text(c, "name");
            x.type = text(c, "type");
            x.dose = text(c, "dose");
            x.frequency = text(c, "frequency");
            x.days = text(c, "days");
            x.notes = text(c, "notes");
            x.purpose = text(c, "purpose");
            x.tamilNote = text(c, "tamil_note");
            x.childId = number(c, "child_id");
            x.bought = number(c, "bought") != 0;
            x.visitDate = text(c, "visit_date");
            x.doctor = text(c, "doctor");
            return x;
        }
    };

    private static final String MEDICINE_SELECT = "SELECT m.*, v.date AS visit_date, v.doctor, v.child_id FROM medicine m JOIN visit v ON v.id=m.visit_id ";

    public List<Medicine> medicines(long visitId) {
        return query(MEDICINE, MEDICINE_SELECT + "WHERE m.visit_id=? ORDER BY m.id", visitId);
    }

    public List<Medicine> medicineHistory(long childId) {
        return query(MEDICINE,
                MEDICINE_SELECT + "WHERE v.child_id=? ORDER BY v.date DESC, m.id DESC", childId);
    }

    public Medicine medicine(long id) {
        return firstOrNull(query(MEDICINE, MEDICINE_SELECT + "WHERE m.id=?", id));
    }

    public void save(Medicine x) {
        ContentValues v = new ContentValues();
        v.put("visit_id", x.visitId);
        v.put("name", x.name);
        v.put("type", x.type);
        v.put("dose", x.dose);
        v.put("frequency", x.frequency);
        v.put("days", x.days);
        v.put("notes", x.notes);
        v.put("purpose", x.purpose);
        v.put("tamil_note", x.tamilNote);
        v.put("bought", x.bought ? 1 : 0);
        x.id = save("medicine", x.id, v);
    }

    public void setBought(long medicineId, boolean bought) {
        ContentValues v = new ContentValues();
        v.put("bought", bought ? 1 : 0);
        save("medicine", medicineId, v);
    }

    public void deleteMedicine(long id) {
        synchronized (Db.LOCK) {
            Db.open(context).delete("reminder", "medicine_id=?",
                    new String[] {String.valueOf(id)});
            delete("medicine", id);
        }
    }

    // ---- Pharmacy purchases ----

    private static final Row<Purchase> PURCHASE_ROW = new Row<Purchase>() {
        @Override
        public Purchase read(Cursor c) {
            Purchase x = new Purchase();
            x.id = number(c, "id");
            x.visitId = number(c, "visit_id");
            x.date = text(c, "date");
            x.note = text(c, "note");
            return x;
        }
    };

    public List<Purchase> purchases(long visitId) {
        return query(PURCHASE_ROW,
                "SELECT * FROM purchase WHERE visit_id=? ORDER BY date DESC, id DESC", visitId);
    }

    public Purchase purchase(long id) {
        return firstOrNull(query(PURCHASE_ROW, "SELECT * FROM purchase WHERE id=?", id));
    }

    public long save(Purchase x) {
        ContentValues v = new ContentValues();
        v.put("visit_id", x.visitId);
        v.put("date", x.date);
        v.put("note", x.note);
        return x.id = save("purchase", x.id, v);
    }

    public void deletePurchase(long id) {
        synchronized (Db.LOCK) {
            deletePhotos(PURCHASE, id);
            delete("purchase", id);
        }
    }

    // ---- Vaccinations ----

    private static final Row<Vaccination> VACCINATION_ROW = new Row<Vaccination>() {
        @Override
        public Vaccination read(Cursor c) {
            Vaccination x = new Vaccination();
            x.id = number(c, "id");
            x.childId = number(c, "child_id");
            x.name = text(c, "name");
            x.doseNumber = (int) number(c, "dose");
            x.dateGiven = text(c, "given");
            x.nextDue = text(c, "due");
            x.notes = text(c, "notes");
            x.childName = text(c, "child_name");
            return x;
        }
    };

    private static final String VACCINATION_SELECT = "SELECT x.*, c.name AS child_name FROM vaccination x JOIN child c ON c.id=x.child_id ";

    public List<Vaccination> vaccinations(long childId) {
        return query(VACCINATION_ROW,
                VACCINATION_SELECT + "WHERE x.child_id=? ORDER BY x.given DESC, x.id DESC",
                childId);
    }

    public List<Vaccination> allVaccinations() {
        return query(VACCINATION_ROW, VACCINATION_SELECT + "ORDER BY x.given DESC, x.id DESC");
    }

    public Vaccination vaccination(long id) {
        return firstOrNull(query(VACCINATION_ROW, VACCINATION_SELECT + "WHERE x.id=?", id));
    }

    public long save(Vaccination x) {
        ContentValues v = new ContentValues();
        v.put("child_id", x.childId);
        v.put("name", x.name);
        v.put("dose", x.doseNumber);
        v.put("given", x.dateGiven);
        v.put("due", x.nextDue);
        v.put("notes", x.notes);
        return x.id = save("vaccination", x.id, v);
    }

    public void deleteVaccination(long id) {
        synchronized (Db.LOCK) {
            deletePhotos(VACCINATION, id);
            delete("vaccination", id);
        }
    }

    // ---- Uploaded documents ----

    private static final Row<Record> RECORD_ROW = new Row<Record>() {
        @Override
        public Record read(Cursor c) {
            Record x = new Record();
            x.id = number(c, "id");
            x.childId = number(c, "child_id");
            x.visitId = number(c, "visit_id");
            x.type = text(c, "type");
            x.title = text(c, "title");
            x.date = text(c, "date");
            x.description = text(c, "description");
            return x;
        }
    };

    public List<Record> records(long childId) {
        return query(RECORD_ROW,
                "SELECT * FROM record WHERE child_id=? ORDER BY date DESC, id DESC", childId);
    }

    public Record record(long id) {
        return firstOrNull(query(RECORD_ROW, "SELECT * FROM record WHERE id=?", id));
    }

    public long save(Record x) {
        ContentValues v = new ContentValues();
        v.put("child_id", x.childId);
        v.put("visit_id", x.visitId);
        v.put("type", x.type);
        v.put("title", x.title);
        v.put("date", x.date);
        v.put("description", x.description);
        return x.id = save("record", x.id, v);
    }

    public void deleteRecord(long id) {
        synchronized (Db.LOCK) {
            deletePhotos(RECORD, id);
            delete("record", id);
        }
    }

    public List<Photo> allPhotos() {
        return query(PHOTO, "SELECT * FROM photo ORDER BY id");
    }

    public List<Purchase> allPurchases() {
        return query(PURCHASE_ROW, "SELECT * FROM purchase");
    }

    // ---- Medicine reminders ----

    private static final Row<Reminder> REMINDER_ROW = new Row<Reminder>() {
        @Override
        public Reminder read(Cursor c) {
            Reminder x = new Reminder();
            x.id = number(c, "id");
            x.childId = number(c, "child_id");
            x.medicineId = number(c, "medicine_id");
            x.medicine = text(c, "medicine");
            x.dose = text(c, "dose");
            x.times = text(c, "times");
            x.food = text(c, "food");
            x.start = text(c, "start_date");
            x.end = text(c, "end_date");
            x.childName = text(c, "child_name");
            x.paused = number(c, "paused") != 0;
            return x;
        }
    };

    private static final String REMINDER_SELECT = "SELECT r.*, c.name AS child_name FROM reminder r JOIN child c ON c.id=r.child_id ";

    public List<Reminder> reminders() {
        return query(REMINDER_ROW, REMINDER_SELECT
                + "ORDER BY c.name COLLATE NOCASE, r.medicine COLLATE NOCASE, r.id");
    }

    public Reminder reminder(long id) {
        return firstOrNull(query(REMINDER_ROW, REMINDER_SELECT + "WHERE r.id=?", id));
    }

    public long save(Reminder x) {
        ContentValues v = new ContentValues();
        v.put("child_id", x.childId);
        v.put("medicine_id", x.medicineId);
        v.put("medicine", x.medicine);
        v.put("dose", x.dose);
        v.put("times", x.times);
        v.put("food", x.food);
        v.put("start_date", x.start);
        v.put("end_date", x.end);
        v.put("paused", x.paused ? 1 : 0);
        return x.id = save("reminder", x.id, v);
    }

    public void deleteReminder(long id) {
        delete("reminder", id);
    }

    private static final Row<Boolean> FOUND = new Row<Boolean>() {
        @Override
        public Boolean read(Cursor c) {
            return Boolean.TRUE;
        }
    };

    public boolean isTaken(long reminderId, String date, String time) {
        return !query(FOUND, "SELECT id FROM intake WHERE reminder_id=? AND date=? AND time=?",
                reminderId, date, time).isEmpty();
    }

    public void setTaken(long reminderId, String date, String time, boolean taken) {
        synchronized (Db.LOCK) {
            if (!taken) {
                AutoBackup.changed(context);
                Db.open(context).delete("intake", "reminder_id=? AND date=? AND time=?",
                        new String[] {String.valueOf(reminderId), date, time});
            } else if (reminder(reminderId) != null && !isTaken(reminderId, date, time)) {
                ContentValues v = new ContentValues();
                v.put("reminder_id", reminderId);
                v.put("date", date);
                v.put("time", time);
                save("intake", 0, v);
            }
        }
    }

    // ---- Emergency contacts ----

    private static final Row<Contact> CONTACT = new Row<Contact>() {
        @Override
        public Contact read(Cursor c) {
            Contact x = new Contact();
            x.id = number(c, "id");
            x.childId = number(c, "child_id");
            x.name = text(c, "name");
            x.phone = text(c, "phone");
            return x;
        }
    };

    public List<Contact> contacts(long childId) {
        return query(CONTACT, "SELECT * FROM contact WHERE child_id=? ORDER BY id", childId);
    }

    public void replaceContacts(long childId, List<Contact> contacts) {
        synchronized (Db.LOCK) {
            SQLiteDatabase db = Db.open(context);
            db.beginTransaction();
            try {
                db.delete("contact", "child_id=?", new String[] {String.valueOf(childId)});
                for (Contact x : contacts) {
                    ContentValues v = new ContentValues();
                    v.put("child_id", childId);
                    v.put("name", x.name);
                    v.put("phone", x.phone);
                    db.insertOrThrow("contact", null, v);
                }
                db.setTransactionSuccessful();
                AutoBackup.changed(context);
            } finally {
                db.endTransaction();
            }
        }
    }

    // ---- Photos ----

    private static final Row<Photo> PHOTO = new Row<Photo>() {
        @Override
        public Photo read(Cursor c) {
            Photo x = new Photo();
            x.id = number(c, "id");
            x.ownerType = text(c, "owner_type");
            x.ownerId = number(c, "owner_id");
            x.file = text(c, "file");
            return x;
        }
    };

    public List<Photo> photos(String ownerType, long ownerId) {
        return query(PHOTO, "SELECT * FROM photo WHERE owner_type=? AND owner_id=? ORDER BY id",
                ownerType, ownerId);
    }

    public Photo photo(long id) {
        return firstOrNull(query(PHOTO, "SELECT * FROM photo WHERE id=?", id));
    }

    /** Records a stored photo. The file is discarded if its owner no longer exists. */
    public void addPhoto(String ownerType, long ownerId, String file) {
        synchronized (Db.LOCK) {
            boolean exists = PRESCRIPTION.equals(ownerType) ? visit(ownerId) != null
                    : PURCHASE.equals(ownerType) ? purchase(ownerId) != null
                    : VACCINATION.equals(ownerType) ? vaccination(ownerId) != null
                    : record(ownerId) != null;
            if (!exists) {
                PhotoStore.delete(context, file);
                return;
            }
            ContentValues v = new ContentValues();
            v.put("owner_type", ownerType);
            v.put("owner_id", ownerId);
            v.put("file", file);
            save("photo", 0, v);
        }
    }

    public void deletePhoto(long id) {
        synchronized (Db.LOCK) {
            Photo photo = photo(id);
            if (photo != null) {
                delete("photo", id);
                PhotoStore.delete(context, photo.file);
            }
        }
    }

    private void deletePhotos(String ownerType, long ownerId) {
        for (Photo photo : photos(ownerType, ownerId)) {
            deletePhoto(photo.id);
        }
    }

    private void delete(String table, long id) {
        synchronized (Db.LOCK) {
            AutoBackup.changed(context);
            Db.open(context).delete(table, "id=?", new String[] {String.valueOf(id)});
        }
    }
}
