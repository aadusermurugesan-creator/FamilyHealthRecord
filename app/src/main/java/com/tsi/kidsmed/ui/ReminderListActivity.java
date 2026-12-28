package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.Switch;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.reminder.MedicineReminders;
import com.tsi.kidsmed.reminder.Reminders;
import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.MedicinePlanner;
import com.tsi.kidsmed.logic.HeaderText;
import android.widget.TextView;

/** All medicine reminders, or those of one member. */
public class ReminderListActivity extends BaseActivity {
    @Override
    void refresh() {
        final long childId = extra(CHILD_ID);
        String today = Dates.today();
        long now = System.currentTimeMillis();
        // Header: how many reminders are active and when the next dose is due.
        int active = 0;
        long nextAt = Long.MAX_VALUE;
        String nextTime = "";
        for (Reminder r : repo.reminders()) {
            if ((childId != 0 && r.childId != childId) || r.paused
                    || r.end.compareTo(today) < 0) {
                continue;
            }
            active++;
            for (String[] alarm : MedicinePlanner.planned(false, r.start, r.end, r.times, now,
                    java.util.TimeZone.getDefault())) {
                long at = MedicinePlanner.triggerAt(alarm[0], alarm[1],
                        java.util.TimeZone.getDefault());
                if (at < nextAt) {
                    nextAt = at;
                    nextTime = Texts.time(this, alarm[1]);
                }
            }
        }
        titles(getString(R.string.medicine_reminders),
                HeaderText.remindersLine(new AppWords(this), active, nextTime));
        content.removeAllViews();
        ReminderNotice.addIfNeeded(this, content);
        final View.OnClickListener add = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(intent(ReminderFormActivity.class, CHILD_ID, childId));
            }
        };
        ui.linkEnd(content, getString(R.string.dose_history), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(intent(DoseHistoryActivity.class, CHILD_ID, childId));
            }
        });
        int count = 0;
        for (final Reminder r : repo.reminders()) {
            if (childId != 0 && r.childId != childId) {
                continue;
            }
            count++;
            boolean finished = r.end.compareTo(today) < 0;
            LinearLayout card = ui.card(content, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(intent(ReminderFormActivity.class, ID, r.id));
                }
            });
            if (r.paused && !finished) {
                card.setBackgroundResource(R.drawable.bg_card_muted);
            }
            // Name, switch and three-dot menu on one row; details below.
            LinearLayout top = new LinearLayout(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(ui.badge(R.drawable.ic_medicine, 0));
            LinearLayout names = ui.column();
            names.setPadding(ui.size(R.dimen.space_m), 0, 0, 0);
            ui.strong(names, r.medicine);
            ui.secondary(names, r.childName + (r.dose.isEmpty() ? "" : HeaderText.SEPARATOR + r.dose)
                    + (r.food.isEmpty() ? "" : HeaderText.SEPARATOR + r.food));
            top.addView(names, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            if (!finished) {
                top.addView(pauseSwitch(r));
            }
            top.addView(ui.overflowButton(getString(R.string.options_for, r.medicine),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            editDeleteSheet(r.childName + ": " + r.medicine,
                                    intent(ReminderFormActivity.class, ID, r.id));
                        }
                    }));
            ui.add(card, top, 0);
            ui.secondary(card, times(r.times));
            if (finished) {
                ui.add(card, ui.statusPill(getString(R.string.finished_label),
                        Ui.Tone.NEUTRAL, 0), R.dimen.space_s, LinearLayout.LayoutParams.WRAP_CONTENT);
            } else if (r.paused) {
                TextView paused = ui.statusPill(getString(R.string.paused), Ui.Tone.NEUTRAL, 0);
                ui.add(card, paused, R.dimen.space_s, LinearLayout.LayoutParams.WRAP_CONTENT);
                ui.secondary(card, getString(R.string.no_reminders_until));
            } else {
                int[] progress = MedicinePlanner.progress(r.start, r.end, today);
                if (progress != null && progress[1] < 365) {
                    int day = Math.max(progress[0], 0);
                    ui.add(card, ui.progressBar(R.drawable.bg_bar_track, R.drawable.bg_bar_fill,
                            progress[1] == 0 ? 0 : day * 100 / progress[1]), R.dimen.space_s,
                            LinearLayout.LayoutParams.MATCH_PARENT);
                    ui.secondary(card, Texts.courseDay(this, r.start, r.end, today)
                            + HeaderText.SEPARATOR
                            + getString(R.string.until_date, Dates.display(r.end)));
                } else {
                    ui.secondary(card, getString(R.string.chip_ongoing) + HeaderText.SEPARATOR
                            + getString(R.string.started_on, Dates.display(r.start)));
                }
            }
        }
        if (count == 0) {
            ui.emptyState(content, R.drawable.ic_bell, getString(R.string.no_reminders),
                    getString(R.string.no_reminders_text), getString(R.string.add_reminder),
                    add);
        } else {
            addFab(add);
        }
    }

    /** The extended floating action button "Add reminder" (indigo, with a plus). */
    private void addFab(View.OnClickListener onClick) {
        android.widget.Button fab = new android.widget.Button(this, null, 0, R.style.Button_Primary);
        fab.setText(getString(R.string.add_reminder_short));
        fab.setBackgroundResource(R.drawable.bg_fab);
        fab.setCompoundDrawablesRelativeWithIntrinsicBounds(
                ui.tinted(R.drawable.ic_add, R.color.on_primary), null, null, null);
        fab.setCompoundDrawablePadding(ui.size(R.dimen.space_s));
        fab.setElevation(ui.size(R.dimen.space_xs));
        fab.setOnClickListener(onClick);
        floating(fab);
        // Keeps the last card clear of the floating button.
        content.setPadding(content.getPaddingLeft(), content.getPaddingTop(),
                content.getPaddingRight(), ui.size(R.dimen.space_bottom) + ui.size(R.dimen.touch) * 2);
    }

    /**
     * Pauses or resumes a reminder without deleting it. Pausing cancels its alarms and removes a
     * dose that is showing; resuming plans the alarms again.
     */
    private Switch pauseSwitch(final Reminder r) {
        Switch toggle = new Switch(this, null, 0, R.style.Switch_M3);
        toggle.setChecked(!r.paused);
        toggle.setMinimumHeight(ui.size(R.dimen.touch));
        toggle.setMinimumWidth(ui.size(R.dimen.touch));
        toggle.setContentDescription(getString(r.paused ? R.string.resume_reminder
                : R.string.pause_reminder, r.medicine));
        toggle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean on) {
                r.paused = !on;
                if (r.paused) {
                    MedicineReminders.dismissAll(ReminderListActivity.this, r);
                }
                repo.save(r);
                Reminders.rescheduleAll(ReminderListActivity.this);
                refresh();
            }
        });
        return toggle;
    }

    private String times(String stored) {
        StringBuilder text = new StringBuilder();
        for (String time : MedicinePlanner.times(stored)) {
            text.append(text.length() == 0 ? "" : ", ").append(Texts.time(this, time));
        }
        return text.toString();
    }
}
