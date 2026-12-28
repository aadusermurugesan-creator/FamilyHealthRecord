package com.tsi.kidsmed.data;

import com.tsi.kidsmed.Lang;
import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.R;
import android.content.Context;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Medicine;
import com.tsi.kidsmed.data.Models.Photo;
import com.tsi.kidsmed.data.Models.Purchase;
import com.tsi.kidsmed.data.Models.Record;
import com.tsi.kidsmed.data.Models.Vaccination;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.logic.Entry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Collects everything recorded as searchable entries for timeline, reports and search. */
public final class Catalog {
    private final Map<String, List<Photo>> photos = new HashMap<String, List<Photo>>();
    private final List<Entry> entries = new ArrayList<Entry>();

    private final Context words;

    private Catalog(Context words) {
        this.words = words;
    }


    public static List<Entry> load(Context context, Repo repo) {
        Catalog catalog = new Catalog(Lang.wrap(context));
        for (Photo photo : repo.allPhotos()) {
            String key = photo.ownerType + photo.ownerId;
            if (!catalog.photos.containsKey(key)) {
                catalog.photos.put(key, new ArrayList<Photo>());
            }
            catalog.photos.get(key).add(photo);
        }
        Map<Long, Purchase> purchases = new HashMap<Long, Purchase>();
        for (Purchase p : repo.allPurchases()) {
            purchases.put(p.id, p);
        }
        for (Child child : repo.children()) {
            catalog.add(repo, child, purchases);
        }
        return catalog.entries;
    }

    private void add(Repo repo, Child child, Map<Long, Purchase> purchases) {
        Map<Long, Visit> visits = new HashMap<Long, Visit>();
        for (Visit v : repo.visits(child.id)) {
            visits.put(v.id, v);
            Entry e = entry(Entry.Kind.VISIT, v.id, child, v.date, v.hospital,
                    v.symptoms.isEmpty() ? words.getString(R.string.hospital_visit) : v.symptoms);
            e.docType = "Prescription";
            attach(e, Repo.PRESCRIPTION, v.id);
            e.searchable("visit prescription", words.getString(R.string.kind_visit),
                    words.getString(R.string.value_prescription), v.doctor, v.symptoms, v.treatment,
                    v.medicineNames);
        }
        for (Medicine m : repo.medicineHistory(child.id)) {
            Visit v = visits.get(m.visitId);
            Entry e = entry(Entry.Kind.MEDICINE, m.id, child, m.visitDate, m.name,
                    m.purpose.isEmpty() ? Texts.value(words, m.type)
                            : Texts.value(words, m.type) + " - " + m.purpose);
            attach(e, Repo.PRESCRIPTION, m.visitId);
            e.searchable("medicine", words.getString(R.string.kind_medicine), m.type, m.dose,
                    m.frequency, m.purpose, m.tamilNote, m.notes, m.doctor,
                    Texts.value(words, m.type));
            if (v != null) {
                e.searchable(v.hospital, v.symptoms);
            }
        }
        for (Purchase p : purchases.values()) {
            Visit v = visits.get(p.visitId);
            if (v != null) {
                Entry e = entry(Entry.Kind.PURCHASE, p.id, child, p.date,
                        words.getString(R.string.pharmacy_purchase),
                        p.note.isEmpty() ? v.hospital : p.note);
                e.docType = "Bill";
                attach(e, Repo.PURCHASE, p.id);
                e.searchable("purchase bill pharmacy", words.getString(R.string.value_bill), p.note, v.hospital, v.doctor, v.symptoms,
                        v.medicineNames);
            }
        }
        for (Vaccination x : repo.vaccinations(child.id)) {
            Entry e = entry(Entry.Kind.VACCINE, x.id, child, x.dateGiven,
                    words.getString(R.string.dose_title, x.name, x.doseNumber),
                    words.getString(R.string.value_vaccination_type));
            e.docType = "Vaccination";
            attach(e, Repo.VACCINATION, x.id);
            e.searchable("vaccination vaccine injection", x.notes);
        }
        for (Record r : repo.records(child.id)) {
            Entry e = entry(Entry.Kind.RECORD, r.id, child, r.date,
                    Texts.recordTitle(words, r.title, r.type), Texts.value(words, r.type));
            e.docType = r.type;
            attach(e, Repo.RECORD, r.id);
            // Also the type as shown on screen, so that it can be searched in Tamil.
            e.searchable("report document", r.type, Texts.value(words, r.type), r.description);
            Visit v = visits.get(r.visitId);
            if (v != null) {
                e.searchable(v.hospital, v.doctor, v.symptoms, v.medicineNames);
            }
        }
    }

    private Entry entry(Entry.Kind kind, long id, Child child, String date, String title,
            String subtitle) {
        Entry e = new Entry(kind, id);
        e.childId = child.id;
        e.date = date;
        e.title = title;
        e.subtitle = child.name + " - " + subtitle;
        e.searchable(child.name, subtitle, Texts.monthTitle(words, date));
        entries.add(e);
        return e;
    }

    private void attach(Entry e, String ownerType, long ownerId) {
        List<Photo> list = photos.get(ownerType + ownerId);
        if (list != null) {
            e.attachments = list.size();
            e.file = list.get(0).file;
        }
    }
}
