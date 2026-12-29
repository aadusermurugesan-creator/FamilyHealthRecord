package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.R;
import android.app.NotificationManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.data.Models.Vaccination;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.Validator;
import com.tsi.kidsmed.reminder.MedicineReminders;
import com.tsi.kidsmed.reminder.Reminders;
import com.tsi.kidsmed.security.AppLock;

/** Add, edit or delete a family member's profile. */
public class ChildFormActivity extends BaseActivity {
    private static final String[] GENDERS = {"Not stated", "Female", "Male", "Other"};
    private static final String NOT_SET = "Not set";
    private static final String[] RELATIONSHIPS = {NOT_SET, "Self", "Spouse", "Son",
            "Daughter", "Father", "Mother", "Brother", "Sister", "Grandparent", "Other"};
    private static final String[] BLOOD =
            {"Unknown", "A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"};

    private Child child;
    private EditText name, dob, height, weight, allergies, history;
    private EditText insProvider, insPolicy, insHolder, insValid, insHelpline, insNotes;
    private Spinner relationship, gender, blood;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        long id = extra(CHILD_ID);
        child = id == 0 ? new Child() : repo.child(id);
        if (child == null) {
            finish();
            return;
        }
        titles(id == 0 ? getString(R.string.add_member) : getString(R.string.edit_profile), id == 0 ? null : child.name);
        LinearLayout basic = group(getString(R.string.basic_details));
        name = ui.field(basic, getString(R.string.name_required), Ui.NAME, child.name);
        relationship = ui.choice(basic, getString(R.string.relationship), RELATIONSHIPS, child.relationship);
        dob = ui.dateField(basic, getString(R.string.dob_required), child.dob);
        gender = ui.choice(basic, getString(R.string.gender), GENDERS, child.gender);
        blood = ui.choice(basic, getString(R.string.blood_group), BLOOD, child.bloodGroup);
        LinearLayout growth = group(getString(R.string.measurements));
        height = ui.field(growth, getString(R.string.height_cm), Ui.DECIMAL, child.height);
        weight = ui.field(growth, getString(R.string.weight_kg), Ui.DECIMAL, child.weight);
        LinearLayout health = group(getString(R.string.health_notes));
        allergies = ui.field(health, getString(R.string.allergies), Ui.MULTILINE, child.allergies);
        history = ui.field(health, getString(R.string.history_notes), Ui.MULTILINE, child.history);
        ui.secondary(health, getString(R.string.avoid_after_saving));
        LinearLayout cover = group(getString(R.string.insurance));
        ui.secondary(cover, getString(R.string.insurance_hint));
        insProvider = ui.field(cover, getString(R.string.ins_provider), Ui.NAME, child.insProvider);
        insPolicy = ui.field(cover, getString(R.string.ins_policy),
                android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS, child.insPolicy);
        insHolder = ui.field(cover, getString(R.string.ins_holder), Ui.NAME, child.insHolder);
        insValid = ui.dateField(cover, getString(R.string.ins_valid), child.insValidTill);
        insHelpline = ui.field(cover, getString(R.string.ins_helpline),
                android.text.InputType.TYPE_CLASS_PHONE, child.insHelpline);
        insNotes = ui.field(cover, getString(R.string.ins_notes), Ui.MULTILINE, child.insNotes);
        ui.primary(dockBar(), getString(R.string.save), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        if (id != 0) {
            deleteButton = ui.destructive(content, getString(R.string.delete_member), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    delete();
                }
            });
        }
        trackChanges();
    }

    private LinearLayout group(String heading) {
        ui.section(content, heading);
        return ui.card(content, (View.OnClickListener) null);
    }

    private void save() {
        boolean valid = new FormCheck()
                .field(name, Validator.required(Ui.value(name), R.string.name))
                .field(dob, Validator.pastDate(Ui.date(dob), R.string.dob, Dates.today(), null))
                .field(height, Validator.optionalNumber(Ui.value(height), R.string.height, 250))
                .field(weight, Validator.optionalNumber(Ui.value(weight), R.string.weight, 400))
                .ok();
        if (!valid) {
            return;
        }
        boolean isNew = child.id == 0;
        child.name = Ui.value(name);
        child.dob = Ui.date(dob);
        String relation = RELATIONSHIPS[relationship.getSelectedItemPosition()];
        child.relationship = NOT_SET.equals(relation) ? "" : relation;
        child.gender = GENDERS[gender.getSelectedItemPosition()];
        child.bloodGroup = BLOOD[blood.getSelectedItemPosition()];
        child.height = Ui.value(height);
        child.weight = Ui.value(weight);
        child.allergies = Ui.value(allergies);
        child.history = Ui.value(history);
        child.insProvider = Ui.value(insProvider);
        child.insPolicy = Ui.value(insPolicy);
        child.insHolder = Ui.value(insHolder);
        child.insValidTill = Ui.date(insValid);
        child.insHelpline = Ui.value(insHelpline);
        child.insNotes = Ui.value(insNotes);
        repo.save(child);
        Reminders.rescheduleAll(this);
        if (isNew) {
            startActivity(intent(ChildActivity.class, CHILD_ID, child.id));
        }
        finish();
    }

    private void delete() {
        MemberDeletion.confirmAndDelete(this, child, new Runnable() {
            @Override
            public void run() {
                startActivity(new Intent(ChildFormActivity.this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
                finish();
            }
        });
    }
}
