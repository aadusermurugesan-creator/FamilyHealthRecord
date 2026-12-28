package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.R;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.tsi.kidsmed.reminder.Reminders;
import com.tsi.kidsmed.reminder.MedicineReminders;
import com.tsi.kidsmed.data.Models.Medicine;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.Validator;

/** Add, edit or delete a hospital visit. */
public class VisitFormActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        long id = extra(VISIT_ID);
        final Visit visit = id == 0 ? new Visit() : repo.visit(id);
        final Child child = visit == null ? null
                : repo.child(id == 0 ? extra(CHILD_ID) : visit.childId);
        if (child == null) {
            finish();
            return;
        }
        if (id == 0) {
            visit.childId = child.id;
            visit.date = Dates.today();
        }
        titles(id == 0 ? getString(R.string.add_visit) : getString(R.string.edit_visit), child.name);
        LinearLayout where = ui.card(content, (View.OnClickListener) null);
        final EditText date = ui.dateField(where, getString(R.string.visit_date_required), visit.date);
        final EditText doctor = ui.field(where, getString(R.string.doctor), Ui.NAME, visit.doctor);
        final EditText hospital = ui.field(where, getString(R.string.hospital_required), Ui.NAME,
                visit.hospital);
        ui.section(content, getString(R.string.what_happened));
        LinearLayout what = ui.card(content, (View.OnClickListener) null);
        final EditText symptoms = ui.field(what, getString(R.string.symptoms), Ui.MULTILINE,
                visit.symptoms);
        final EditText treatment = ui.field(what, getString(R.string.treatment_notes), Ui.MULTILINE,
                visit.treatment);
        ui.primary(dockBar(), getString(R.string.save_visit), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean valid = new FormCheck()
                        .field(date, Validator.pastDate(Ui.date(date), R.string.visit_date, Dates.today(), child.dob))
                        .field(hospital,
                                Validator.required(Ui.value(hospital), R.string.hospital))
                        .ok();
                if (!valid) {
                    return;
                }
                boolean isNew = visit.id == 0;
                visit.date = Ui.date(date);
                visit.hospital = Ui.value(hospital);
                visit.doctor = Ui.value(doctor);
                visit.symptoms = Ui.value(symptoms);
                visit.treatment = Ui.value(treatment);
                repo.save(visit);
                if (isNew) {
                    startActivity(intent(VisitActivity.class, VISIT_ID, visit.id));
                }
                finish();
            }
        });
        if (id != 0) {
            deleteButton = ui.destructive(content, getString(R.string.delete_visit), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    confirm(getString(R.string.delete_visit_q),
                            getString(R.string.delete_visit_text),
                            getString(R.string.delete), new Runnable() {
                                @Override
                                public void run() {
                                    for (Medicine m : repo.medicines(visit.id)) {
                                        MedicineReminders.dismissForMedicine(
                                                VisitFormActivity.this, m.id);
                                    }
                                    repo.deleteVisit(visit.id);
                                    Reminders.rescheduleAll(VisitFormActivity.this);
                                    startActivity(intent(ChildActivity.class, CHILD_ID, child.id)
                                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
                                    finish();
                                }
                            });
                }
            });
        }
        trackChanges();
    }
}
