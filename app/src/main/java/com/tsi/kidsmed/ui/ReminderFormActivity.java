package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TimePicker;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Medicine;
import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.MedicinePlanner;
import com.tsi.kidsmed.logic.Validator;
import com.tsi.kidsmed.reminder.MedicineReminders;
import com.tsi.kidsmed.reminder.Reminders;

import java.util.Calendar;
import java.util.List;
import java.util.TreeSet;

/**
 * Add or edit a medicine reminder. Every value comes from the user (or from the medicine they
 * recorded); no dose or time is ever proposed.
 */
public class ReminderFormActivity extends BaseActivity {
    static final String MEDICINE_ID = "medicine_id";

    private Reminder reminder;
    private List<Child> children;
    /** 1 when the member list starts with a "choose" entry. */
    private int offset;
    private final TreeSet<String> times = new TreeSet<String>();
    private Spinner member;
    private EditText medicine, dose, food, start, end;
    private LinearLayout chips;
    private android.widget.TextView timesError;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        children = repo.children();
        long id = extra(ID);
        reminder = id == 0 ? new Reminder() : repo.reminder(id);
        if (reminder == null || children.isEmpty()) {
            if (children.isEmpty()) {
                toast(getString(R.string.add_member_first));
            }
            finish();
            return;
        }
        if (id == 0) {
            reminder.childId = extra(CHILD_ID);
            reminder.start = Dates.today();
            Medicine from = extra(MEDICINE_ID) == 0 ? null : repo.medicine(extra(MEDICINE_ID));
            if (from != null) {
                reminder.childId = from.childId;
                reminder.medicineId = from.id;
                reminder.medicine = from.name;
                reminder.dose = from.dose;
            }
            if (state == null) {
                Permissions.requestNotifications(this);
            }
        }
        times.addAll(MedicinePlanner.times(reminder.times));
        titles(getString(reminder.id == 0 ? R.string.add_medicine_reminder
                : R.string.medicine_reminder), null);
        final LinearLayout notices = ui.column();
        content.addView(notices);
        ReminderNotice.addIfNeeded(this, notices);

        // With several members and none preselected, the user must pick: never guess whose.
        offset = children.size() > 1 && reminder.childId == 0 ? 1 : 0;
        String[] names = new String[children.size() + offset];
        names[0] = getString(R.string.choose_member);
        int selected = 0;
        for (int i = 0; i < children.size(); i++) {
            names[i + offset] = children.get(i).name;
            if (children.get(i).id == reminder.childId) {
                selected = i + offset;
            }
        }
        LinearLayout form = ui.card(content, (View.OnClickListener) null);
        member = ui.spinner(form, getString(R.string.family_member), names, names[selected]);
        member.setSelection(selected);
        medicine = ui.field(form, getString(R.string.medicine_required), Ui.TEXT, reminder.medicine);
        dose = ui.field(form, getString(R.string.dose_as_prescribed), Ui.TEXT, reminder.dose);
        ui.secondary(form, getString(R.string.reminder_times));
        chips = ui.column();
        ui.add(form, chips, 0);
        timesError = ui.error(form, "");
        timesError.setVisibility(View.GONE);
        ui.secondaryButton(form, getString(R.string.add_time), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTime();
            }
        });
        food = ui.field(form, getString(R.string.food_field), Ui.TEXT,
                reminder.food);
        LinearLayout dates = new LinearLayout(this);
        LinearLayout from = ui.column();
        LinearLayout to = ui.column();
        start = ui.dateField(from, getString(R.string.from_required), reminder.start);
        end = ui.dateField(to, getString(R.string.to_required), reminder.end);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        half.rightMargin = ui.size(R.dimen.space_s);
        dates.addView(from, half);
        dates.addView(to, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        ui.add(form, dates, 0);
        showTimes();

        LinearLayout note = ui.card(content, R.drawable.bg_card_amber);
        ui.secondary(note, getString(R.string.reminds_only));
        ui.primary(dockBar(), getString(R.string.save_reminder), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveWithWarning();
            }
        });
        ui.secondaryButton(content, getString(R.string.cancel), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBackPressed();
            }
        });
        if (id != 0) {
            deleteButton = ui.destructive(content, getString(R.string.delete_reminder), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    delete();
                }
            });
        }
        trackChanges();
        // Restored after the line above, so that changed times still count as unsaved.
        if (state != null) {
            times.clear();
            times.addAll(MedicinePlanner.times(state.getString("times")));
            showTimes();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("times", MedicinePlanner.join(times));
    }

    @Override
    String extraFormValue() {
        return MedicinePlanner.join(times);
    }

    /** The picker starts at the current time, which is not a suggestion of when to take it. */
    private void pickTime() {
        Calendar now = Calendar.getInstance();
        Ui.secure(this, new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override
            public void onTimeSet(TimePicker view, int hour, int minute) {
                times.add(MedicinePlanner.time(hour, minute));
                timesError.setVisibility(View.GONE);
                showTimes();
            }
        }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE),
                android.text.format.DateFormat.is24HourFormat(this))).show();
    }

    private void showTimes() {
        chips.removeAllViews();
        LinearLayout row = null;
        int index = 0;
        for (final String time : times) {
            if (index % 3 == 0) {
                row = new LinearLayout(this);
                ui.add(chips, row, R.dimen.space_s);
            }
            Button chip = ui.pill(Texts.time(this, time), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            times.remove(time);
                            showTimes();
                        }
                    });
            chip.setBackgroundResource(R.drawable.bg_time_chip);
            chip.setTextColor(getResources().getColor(R.color.text));
            chip.setContentDescription(getString(R.string.remove_time, Texts.time(this, time)));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            params.rightMargin = ui.size(R.dimen.space_s);
            row.addView(chip, params);
            index++;
        }
        // Keep the last row's chips the same width as the others.
        for (; row != null && index % 3 != 0; index++) {
            row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        }
    }

    private void saveWithWarning() {
        int position = member.getSelectedItemPosition() - offset;
        if (position < 0) {
            toast(getString(R.string.choose_the_member));
            return;
        }
        final Child child = children.get(position);
        String warning = ui.avoidWarning(Ui.value(medicine), repo.avoidList(child.id));
        if (warning.isEmpty()) {
            save(child);
            return;
        }
        confirm(getString(R.string.warn_avoid_title),
                getString(R.string.warn_reminder_text, warning),
                getString(R.string.set_anyway), new Runnable() {
                    @Override
                    public void run() {
                        save(child);
                    }
                });
    }

    private void save(Child child) {
        String from = Ui.date(start);
        String to = Ui.date(end);
        String toError = Texts.problem(this, Validator.required(to, R.string.to_date));
        if (toError == null && to.compareTo(from) < 0) {
            toError = getString(R.string.to_before_from);
        } else if (toError == null && to.compareTo(Dates.today()) < 0) {
            toError = getString(R.string.to_passed);
        }
        boolean valid = new FormCheck()
                .field(medicine, Validator.required(Ui.value(medicine), R.string.medicine))
                .field(start, Validator.required(from, R.string.from_date))
                .field(end, toError)
                .ok();
        if (times.isEmpty()) {
            timesError.setText(getString(R.string.add_one_time));
            timesError.setVisibility(View.VISIBLE);
            valid = false;
        }
        if (!valid) {
            return;
        }
        MedicineReminders.dismissAll(this, reminder);
        // A reminder moved to another member is no longer tied to the prescribed medicine.
        if (reminder.childId != child.id && reminder.id != 0) {
            reminder.medicineId = 0;
        }
        reminder.childId = child.id;
        reminder.medicine = Ui.value(medicine);
        reminder.dose = Ui.value(dose);
        reminder.times = MedicinePlanner.join(times);
        reminder.food = Ui.value(food);
        reminder.start = from;
        reminder.end = to;
        repo.save(reminder);
        Reminders.rescheduleAll(this);
        toast(MedicineReminders.exactAllowed(this) ? getString(R.string.reminder_saved)
                : getString(R.string.reminder_saved_late));
        finish();
    }

    private void delete() {
        confirm(getString(R.string.delete_reminder_q), getString(R.string.taken_marks_removed), getString(R.string.delete),
                new Runnable() {
                    @Override
                    public void run() {
                        MedicineReminders.dismissAll(ReminderFormActivity.this, reminder);
                        repo.deleteReminder(reminder.id);
                        Reminders.rescheduleAll(ReminderFormActivity.this);
                        finish();
                    }
                });
    }
}
