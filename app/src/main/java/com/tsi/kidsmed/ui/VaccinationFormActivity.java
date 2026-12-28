package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.R;
import android.app.NotificationManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Vaccination;
import com.tsi.kidsmed.data.Repo;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.Validator;
import com.tsi.kidsmed.reminder.Reminders;

/** Add, edit or delete a vaccination or injection. */
public class VaccinationFormActivity extends PhotoActivity {
    private Vaccination record;
    private Child child;
    private EditText name, dose, given, due, notes;
    private LinearLayout photos;
    private Button delete;
    /** Name the parent chose to record despite an avoid warning, before adding a photo. */
    private String acceptedName;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        long id = state != null ? state.getLong("record_id") : extra(ID);
        record = id == 0 ? new Vaccination() : repo.vaccination(id);
        child = record == null ? null
                : repo.child(id == 0 ? extra(CHILD_ID) : record.childId);
        if (child == null) {
            finish();
            return;
        }
        if (id == 0) {
            record.childId = child.id;
            record.dateGiven = Dates.today();
            String preset = getIntent().getStringExtra("name");
            record.name = preset == null ? "" : preset;
            record.doseNumber = getIntent().getIntExtra("dose", 1);
        }
        if (state == null) {
            Permissions.requestNotifications(this);
        }
        titles(id == 0 ? getString(R.string.add_vaccination) : getString(R.string.edit_vaccination), child.name);
        ui.safetyBox(content, child.allergies, repo.avoidList(child.id));
        LinearLayout form = ui.card(content, (View.OnClickListener) null);
        name = ui.field(form, getString(R.string.vaccine_name_required), Ui.TEXT, record.name);
        dose = ui.field(form, getString(R.string.dose_number_required), Ui.WHOLE,
                String.valueOf(record.doseNumber));
        given = ui.dateField(form, getString(R.string.date_given_required), record.dateGiven);
        due = ui.dateField(form, getString(R.string.next_due_optional), record.nextDue);
        ui.secondary(form, getString(R.string.reminder_day_before));
        ui.textButton(form, getString(R.string.clear_next_due), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                due.setText("");
            }
        });
        notes = ui.field(form, getString(R.string.notes), Ui.MULTILINE, record.notes);
        ui.section(content, getString(R.string.photo_optional));
        photos = ui.column();
        content.addView(photos);
        photoButtons(content, Repo.VACCINATION, new Owner() {
            @Override
            public long id() {
                // Adding a photo saves the record, so the avoid warning applies here too.
                final String entered = Ui.value(name);
                String warning = ui.avoidWarning(entered, repo.avoidList(child.id));
                if (!warning.isEmpty() && !entered.equals(acceptedName)) {
                    confirmAvoided(warning, new Runnable() {
                        @Override
                        public void run() {
                            acceptedName = entered;
                            toast(getString(R.string.add_photo_again));
                        }
                    });
                    return 0;
                }
                return save() ? record.id : 0;
            }
        });
        ui.primary(dockBar(), getString(R.string.save), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveWithWarning();
            }
        });
        delete = ui.destructive(content, getString(R.string.delete), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirm(getString(R.string.delete_record_q), getString(R.string.vaccine_delete_text),
                        getString(R.string.delete), new Runnable() {
                            @Override
                            public void run() {
                                delete();
                            }
                        });
            }
        });
        showDelete();
        trackChanges();
    }

    /** Only a saved record can be deleted. */
    private void showDelete() {
        delete.setVisibility(record.id == 0 ? View.GONE : View.VISIBLE);
    }

    private void saveWithWarning() {
        String warning = ui.avoidWarning(Ui.value(name), repo.avoidList(child.id));
        if (warning.isEmpty()) {
            if (save()) {
                finish();
            }
            return;
        }
        confirmAvoided(warning, new Runnable() {
            @Override
            public void run() {
                if (save()) {
                    finish();
                }
            }
        });
    }

    private void confirmAvoided(String warning, Runnable onYes) {
        confirm(getString(R.string.warn_avoid_title),
                getString(R.string.warn_record_text, warning),
                getString(R.string.record_anyway), onYes);
    }

    private boolean save() {
        boolean valid = new FormCheck()
                .field(name, Validator.required(Ui.value(name), R.string.name))
                .field(dose, Validator.first(
                        Validator.required(Ui.value(dose), R.string.dose_number),
                        Validator.optionalWhole(Ui.value(dose), R.string.dose_number, 99)))
                .field(given, Validator.pastDate(Ui.date(given), R.string.date_given, Dates.today(), child.dob))
                .field(due, Validator.nextDue(Ui.date(due), Ui.date(given)))
                .ok();
        if (!valid) {
            return false;
        }
        record.name = Ui.value(name);
        record.doseNumber = Integer.parseInt(Ui.value(dose));
        record.dateGiven = Ui.date(given);
        record.nextDue = Ui.date(due);
        record.notes = Ui.value(notes);
        repo.save(record);
        trackChanges();
        showDelete();
        dismissNotification();
        Reminders.rescheduleAll(this);
        return true;
    }

    private void delete() {
        repo.deleteVaccination(record.id);
        dismissNotification();
        Reminders.rescheduleAll(this);
        finish();
    }

    private void dismissNotification() {
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel((int) record.id);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (record != null) {
            state.putLong("record_id", record.id);
        }
    }

    @Override
    void refresh() {
        if (photos != null && record != null) {
            showDelete();
            photos.removeAllViews();
            thumbnails(photos, Repo.VACCINATION, record.id);
        }
    }
}
