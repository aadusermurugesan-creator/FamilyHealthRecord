package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.R;
import android.view.View;
import android.widget.LinearLayout;

import com.tsi.kidsmed.data.Models.Avoid;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Medicine;
import com.tsi.kidsmed.data.Models.Purchase;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.data.Repo;
import com.tsi.kidsmed.logic.Dates;

import java.util.List;

/**
 * Everything the parent recorded about one medicine. Nothing is generated: no explanation or
 * advice beyond the typed text.
 */
public class MedicineDetailActivity extends PhotoActivity {
    @Override
    void refresh() {
        final Medicine medicine = repo.medicine(extra(ID));
        Visit visit = medicine == null ? null : repo.visit(medicine.visitId);
        final Child child = visit == null ? null : repo.child(visit.childId);
        if (child == null) {
            finish();
            return;
        }
        // Second line: the dose as recorded (when there is one) and who it is for.
        titles(medicine.name.isEmpty() ? getString(R.string.medicine_details) : medicine.name,
                (medicine.dose.isEmpty() ? "" : medicine.dose + com.tsi.kidsmed.logic.HeaderText.SEPARATOR)
                        + child.name);
        content.removeAllViews();
        List<Avoid> avoid = repo.avoidList(child.id);
        ui.safetyBox(content, child.allergies, avoid);

        LinearLayout card = ui.card(content, (View.OnClickListener) null);
        final String options = getString(R.string.options_for, medicine.name);
        ui.headline(card, medicine.name, options, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editDeleteSheet(medicine.name, intent(MedicineFormActivity.class, ID, medicine.id)
                        .putExtra(VISIT_ID, medicine.visitId));
            }
        });
        ui.chip(card, medicine.bought ? getString(R.string.bought) : getString(R.string.not_bought),
                medicine.bought ? Ui.Tone.SUCCESS : Ui.Tone.WARNING);
        String warning = ui.avoidWarning(medicine.name, avoid);
        if (!warning.isEmpty()) {
            ui.chip(card, warning, Ui.Tone.DANGER);
        }
        ui.detail(card, getString(R.string.type), Texts.value(this, medicine.type));
        ui.detail(card, getString(R.string.purpose),
                medicine.purpose.isEmpty() ? getString(R.string.not_recorded) : medicine.purpose);
        ui.detail(card, getString(R.string.tamil_note), medicine.tamilNote);
        ui.detail(card, getString(R.string.dose), medicine.dose);
        ui.detail(card, getString(R.string.frequency), medicine.frequency);
        ui.detail(card, getString(R.string.duration), medicine.days.isEmpty() ? "" : getResources().getQuantityString(
                R.plurals.days_count, "1".equals(medicine.days) ? 1 : 2, medicine.days));
        ui.detail(card, getString(R.string.notes), medicine.notes);

        ui.section(content, getString(R.string.prescribed_at));
        final long visitId = visit.id;
        LinearLayout at = ui.card(content, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(intent(VisitActivity.class, VISIT_ID, visitId));
            }
        });
        ui.strong(at, visit.hospital);
        ui.detail(at, getString(R.string.family_member), child.name);
        ui.detail(at, getString(R.string.date), Dates.display(visit.date));
        ui.detail(at, getString(R.string.doctor), visit.doctor);
        ui.detail(at, getString(R.string.symptoms), visit.symptoms);

        ui.section(content, getString(R.string.prescription_photos));
        final long ownerVisit = visit.id;
        thumbnails(content, Repo.PRESCRIPTION, visit.id, visit.date, new Owner() {
            @Override
            public long id() {
                return ownerVisit;
            }
        });
        for (final Purchase p : repo.purchases(visit.id)) {
            ui.section(content, getString(R.string.purchase_on, Dates.display(p.date)));
            thumbnails(content, Repo.PURCHASE, p.id, p.date, new Owner() {
                @Override
                public long id() {
                    return p.id;
                }
            });
        }

            // Only a medicine the family recorded can be looked up: this screen shows one.
        ui.secondaryButton(content, getString(R.string.read_online), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                OnlineLookup.ask(MedicineDetailActivity.this, medicine.name);
            }
        });
        // Directly under the button: what leaves the phone.
        ui.secondary(content, getString(R.string.lookup_privacy_note));

        showHistory(child.id, medicine);

        ui.primary(content, getString(R.string.set_a_reminder), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(intent(ReminderFormActivity.class,
                        ReminderFormActivity.MEDICINE_ID, medicine.id));
            }
        });
    }

    private void showHistory(long childId, Medicine current) {
        ui.section(content, getString(R.string.history_of_medicine));
        int others = 0;
        for (final Medicine m : repo.medicineHistory(childId)) {
            if (m.id == current.id || !m.name.trim().equalsIgnoreCase(current.name.trim())) {
                continue;
            }
            others++;
            ui.card(content, Dates.display(m.visitDate), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(intent(MedicineDetailActivity.class, ID, m.id));
                }
            }, m.doctor.isEmpty() ? "" : getString(R.string.doctor_line, m.doctor),
                    MedicineFormActivity.summary(this, m));
        }
        if (others == 0) {
            ui.secondary(content, getString(R.string.no_other_entry));
        }
    }
}
