package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.logic.HeaderText;
import com.tsi.kidsmed.logic.Words;

import com.tsi.kidsmed.Texts;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.AutoBackup;
import com.tsi.kidsmed.data.Catalog;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.logic.Entry;
import com.tsi.kidsmed.logic.NextDose;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.data.Models.Vaccination;
import com.tsi.kidsmed.logic.BackupAge;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.MedicinePlanner;
import com.tsi.kidsmed.logic.ProfileText;
import com.tsi.kidsmed.logic.VaccineSchedule;
import com.tsi.kidsmed.reminder.MedicineReminders;
import com.tsi.kidsmed.reminder.Reminders;
import com.tsi.kidsmed.security.AppLock;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.TimeZone;

/** Home dashboard. */
public class MainActivity extends BaseActivity {
    /** A dose counts as due, and can be marked, this long before its time. */
    private static final long EARLY_MILLIS = 30L * 60 * 1000;

    private boolean askNotifications;

    /** One dose scheduled for today. */
    private static final class Dose {
        final Reminder reminder;
        final String time;
        /** When the dose is due today, in milliseconds. */
        final long at;
        final boolean taken;

        Dose(Reminder reminder, String time, long at, boolean taken) {
            this.reminder = reminder;
            this.time = time;
            this.at = at;
            this.taken = taken;
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!WelcomeActivity.seen(this)) {
            startActivity(new Intent(this, WelcomeActivity.class));
            finish();
            return;
        }
        if (state == null && Tasks.busyMessage == null) {
            askNotifications = true;
            // Re-arms alarms that a force stop would have removed.
            Reminders.rescheduleAll(this);
        }
    }

    @Override
    int tab() {
        return 0;
    }

    /** Who the home screen is filtered to: 0 = everyone. Kept in memory only. */
    private static long selectedChildId;

    @Override
    void refresh() {
        // Asked here, after any PIN entry.
        if (askNotifications) {
            askNotifications = false;
            Permissions.requestNotifications(this);
        }
        content.removeAllViews();
        final List<Child> children = repo.children();
        String today = Dates.today();
        if (repo.child(selectedChildId) == null) {
            selectedChildId = 0;
        }
        List<Dose> doses = todaysDoses(today);
        showHeader(children, doses, today);
        if (children.isEmpty()) {
            ui.emptyState(content, R.drawable.ic_person, getString(R.string.no_members_title),
                    getString(R.string.no_members_text), getString(R.string.add_member),
                    start(ChildFormActivity.class));
            showDisclaimerOnce();
            return;
        }
        showMemberChips(children, today);
        showMedicines(today, doses);
        toastIfNoDoses(doses, today);
        ui.section(content, getString(R.string.quick_actions));
        ui.actions(content,
                new Ui.Tile(R.drawable.ic_add_visit, getString(R.string.add_visit_tile), null, 4,
                        forChild(getString(R.string.visit_for_whom), VisitFormActivity.class)),
                new Ui.Tile(R.drawable.ic_medicine, getString(R.string.add_medicine), null, 3,
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                addMedicine();
                            }
                        }),
                new Ui.Tile(R.drawable.ic_upload, getString(R.string.upload_report), null, 1,
                        forChild(getString(R.string.upload_for_whom), RecordFormActivity.class)),
                new Ui.Tile(R.drawable.ic_emergency, getString(R.string.emergency_card), null, 0,
                        forChild(getString(R.string.emergency_for_whom),
                                EmergencyActivity.class)));
        showNextVaccine(today);
        if (AutoBackup.isSetUp(this)) {
            // The routine status lives under More. The dashboard shows a card only when the
            // backup needs attention (an error or paused), so a failing backup is never silent.
            if (!AutoBackup.error(this).isEmpty() || AutoBackup.isPaused(this)) {
                showAutoBackup();
            }
        } else {
            showBackupAge(today);
        }
        showRecent();
        showDisclaimerOnce();
        offerAutoBackup();
    }

    /** "Name - age" chips, a trailing Add chip, and the allergy pill of the selected member. */
    private void showMemberChips(final List<Child> children, String today) {
        String[] labels = new String[children.size()];
        int selected = -1;
        for (int i = 0; i < labels.length; i++) {
            Child child = children.get(i);
            labels[i] = child.name + " \u00b7 " + Texts.age(this, child.dob, today);
            if (child.id == selectedChildId) {
                selected = i;
            }
        }
        if (children.size() > 2) {
            showMemberSelector(children, labels, selected);
        } else {
            ui.memberChips(content, labels, selected, new Ui.Selection() {
                @Override
                public void selected(int index) {
                    selectedChildId = index < 0 ? 0 : children.get(index).id;
                    refresh();
                }
            }, getString(R.string.chip_all), getString(R.string.add_member),
                    start(ChildFormActivity.class));
        }
        ui.linkEnd(content, getString(R.string.manage_family), start(FamilyListActivity.class));
        if (selectedChildId != 0) {
            Child child = repo.child(selectedChildId);
            ui.allergyPill(content, child.allergies, repo.avoidList(child.id));
        }
    }

    /**
     * Three or more members do not fit in one row, so a drop-down opens the list: whole family,
     * each member, and "Add new member" at the end. The round "+" next to it stays visible.
     */
    private void showMemberSelector(final List<Child> children, final String[] labels,
            final int selected) {
        String current = selected < 0 ? getString(R.string.all_family)
                : children.get(selected).name;
        ui.memberSelector(content, getString(R.string.showing), current, selected < 0,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        final String[] names = new String[children.size() + 2];
                        names[0] = getString(R.string.all_family);
                        for (int i = 0; i < labels.length; i++) {
                            names[i + 1] = labels[i];
                        }
                        names[names.length - 1] = getString(R.string.add_member_option);
                        new SecureBuilder(MainActivity.this)
                                .setTitle(getString(R.string.show_records_for))
                                .setSingleChoiceItems(names, selected + 1,
                                        new android.content.DialogInterface.OnClickListener() {
                                            @Override
                                            public void onClick(
                                                    android.content.DialogInterface dialog,
                                                    int which) {
                                                dialog.dismiss();
                                                if (which == names.length - 1) {
                                                    startActivity(new Intent(MainActivity.this,
                                                            ChildFormActivity.class));
                                                    return;
                                                }
                                                selectedChildId = which == 0 ? 0
                                                        : children.get(which - 1).id;
                                                refresh();
                                            }
                                        })
                                .setNegativeButton(getString(R.string.cancel), null)
                                .show();
                    }
                }, getString(R.string.add_member), start(ChildFormActivity.class));
    }

    /** Last few things that happened, for the selected member or everyone. */
    private void showRecent() {
        List<Entry> shown = new ArrayList<Entry>();
        for (Entry e : Entry.filter(Catalog.load(this, repo), "", selectedChildId, null,
                false, null)) {
            if (e.kind != Entry.Kind.MEDICINE && shown.size() < 3) {
                shown.add(e);
            }
        }
        if (shown.isEmpty()) {
            return;
        }
        ui.section(content, getString(R.string.recent_activity));
        for (Entry e : shown) {
            EntryRows.add(this, content, e);
        }
    }

    /** Medicine: pick the member, then the visit it was prescribed at. */
    private void addMedicine() {
        chooseSelectedOrAsk(getString(R.string.medicine_for_whom), new ChildChoice() {
            @Override
            public void chosen(final long childId) {
                final List<Visit> visits = repo.visits(childId);
                if (visits.isEmpty()) {
                    toast(getString(R.string.add_visit_first));
                    startActivity(intent(VisitFormActivity.class, CHILD_ID, childId));
                } else if (visits.size() == 1) {
                    startActivity(intent(MedicineFormActivity.class, VISIT_ID,
                            visits.get(0).id));
                } else {
                    String[] names = new String[visits.size()];
                    for (int i = 0; i < names.length; i++) {
                        names[i] = Dates.display(visits.get(i).date) + "  "
                                + visits.get(i).hospital;
                    }
                    new SecureBuilder(MainActivity.this)
                            .setTitle(getString(R.string.pick_visit_title))
                            .setItems(names, new android.content.DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(android.content.DialogInterface d, int which) {
                                    startActivity(intent(MedicineFormActivity.class, VISIT_ID,
                                            visits.get(which).id));
                                }
                            })
                            .show();
                }
            }
        });
    }

    /** Uses the member selected with the chips; asks only when none is selected. */
    private void chooseSelectedOrAsk(String question, ChildChoice choice) {
        if (selectedChildId != 0 && repo.child(selectedChildId) != null) {
            choice.chosen(selectedChildId);
        } else {
            chooseChild(question, choice);
        }
    }

    // ---- Header: date, status title, next dose line, progress and the search and lock buttons ----

    private void showHeader(List<Child> children, List<Dose> doses, String today) {
        long now = System.currentTimeMillis();
        Words words = new AppWords(this);
        int taken = 0;
        List<NextDose.Slot> slots = new ArrayList<NextDose.Slot>();
        for (Dose d : doses) {
            slots.add(new NextDose.Slot(d.at, d.taken));
            if (d.taken) {
                taken++;
            }
        }
        int next = NextDose.pick(slots, now);
        int missed = NextDose.missed(slots, now);
        String medicine = "";
        String member = "";
        String time = "";
        if (next >= 0) {
            medicine = doses.get(next).reminder.medicine;
            member = doses.get(next).reminder.childName;
            time = Texts.time(this, doses.get(next).time);
        }
        clearHeaderActions();
        eyebrow(HeaderText.eyebrow(now, TimeZone.getDefault(),
                getResources().getConfiguration().locale));
        bigTitle();
        titles(HeaderText.homeTitle(words, doses.size(), taken, missed),
                HeaderText.homeLine(words, !children.isEmpty(), medicine, member, time));
        headerExtra.removeAllViews();
        if (doses.isEmpty()) {
            headerExtra.setVisibility(View.GONE);
        } else {
            headerExtra.setVisibility(View.VISIBLE);
            TextView progress = new TextView(this, null, 0, R.style.Text_HeaderLine);
            progress.setText(HeaderText.homeProgress(words, doses.size(), taken, missed));
            headerExtra.addView(progress);
            ui.add(headerExtra, ui.progressBar(R.drawable.bg_bar_header_track,
                    R.drawable.bg_bar_header_fill, HeaderText.percent(doses.size(), taken)),
                    R.dimen.space_s, LinearLayout.LayoutParams.MATCH_PARENT);
        }
        headerAction(R.drawable.ic_search, getString(R.string.search), start(SearchActivity.class));
        boolean locked = AppLock.isEnabled(this);
        headerAction(locked ? R.drawable.ic_lock : R.drawable.ic_lock_open,
                getString(locked ? R.string.lock_on_desc : R.string.lock_off_desc),
                start(AppLockActivity.class));
    }

    /** Day for which the "No doses today" toast was last shown (once per day and app start). */
    private static String noDoseToastDay = "";

    /** Replaces the old permanent "No doses today" header: a short toast, once per day. */
    private void toastIfNoDoses(List<Dose> doses, String today) {
        if (doses.isEmpty() && !today.equals(noDoseToastDay)) {
            noDoseToastDay = today;
            toast(getString(R.string.home_none));
        }
    }

    /** Shown once after install or update; "Read more" opens the About screen. */
    private void showDisclaimerOnce() {
        final SharedPreferences prefs = getSharedPreferences("app", MODE_PRIVATE);
        if (prefs.getBoolean("disclaimer_seen", false)) {
            return;
        }
        prefs.edit().putBoolean("disclaimer_seen", true).apply();
        new SecureBuilder(this)
                .setTitle(R.string.disclaimer_title)
                .setMessage(R.string.disclaimer_text)
                .setPositiveButton(getString(R.string.i_understand), null)
                .setNeutralButton(getString(R.string.read_more),
                        new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface d, int which) {
                                startActivity(new Intent(MainActivity.this, AboutActivity.class));
                            }
                        })
                .show();
    }

    /** Today's planned doses (paused reminders show none), filtered by the selected member. */
    private List<Dose> todaysDoses(String today) {
        final List<Dose> doses = new ArrayList<Dose>();
        for (Reminder r : repo.reminders()) {
            if (selectedChildId != 0 && r.childId != selectedChildId) {
                continue;
            }
            if (MedicinePlanner.shows(r.paused, r.start, r.end, today)) {
                for (String time : MedicinePlanner.times(r.times)) {
                    doses.add(new Dose(r, time, MedicinePlanner.triggerAt(
                            today, time, TimeZone.getDefault()),
                            repo.isTaken(r.id, today, time)));
                }
            }
        }
        Collections.sort(doses, new Comparator<Dose>() {
            @Override
            public int compare(Dose a, Dose b) {
                return a.time.compareTo(b.time);
            }
        });
        return doses;
    }

    private void showMedicines(final String today, final List<Dose> doses) {
        if (!repo.reminders().isEmpty()) {
            ReminderNotice.addIfNeeded(this, content);
        }
        final long now = System.currentTimeMillis();
        if (doses.isEmpty()) {
            return;
        }
        showNextDose(doses, today, now);
        ui.section(content, getString(R.string.todays_doses));
        LinearLayout card = ui.card(content, (View.OnClickListener) null);
        final Dose heroDose = heroOf(doses, now);
        for (final Dose dose : doses) {
            final Reminder r = dose.reminder;
            View state;
            if (dose.taken) {
                TextView pill = ui.statusPill(getString(R.string.taken), Ui.Tone.SUCCESS,
                        R.drawable.ic_check);
                state = ui.touchTarget(pill, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirm(getString(R.string.mark_not_taken), r.childName + ": " + r.medicine,
                                getString(R.string.not_taken), new Runnable() {
                                    @Override
                                    public void run() {
                                        repo.setTaken(r.id, today, dose.time, false);
                                        refresh();
                                    }
                                });
                    }
                });
                state.setContentDescription(getString(R.string.taken_undo));
            } else if (dose == heroDose) {
                state = ui.touchTarget(ui.statusPill(getString(R.string.due), Ui.Tone.WARNING,
                        0), null);
            } else if (dose.at - EARLY_MILLIS <= now) {
                state = ui.tonal(getString(R.string.mark_taken), R.drawable.ic_check,
                        markTaken(dose, today, false));
            } else {
                state = ui.touchTarget(ui.statusPill(getString(R.string.later), Ui.Tone.WARNING,
                        0), null);
            }
            ui.line(card, r.childName + ": " + r.medicine,
                    Texts.time(this, dose.time)
                            + (r.dose.isEmpty() ? "" : ", " + r.dose)
                            + (r.food.isEmpty() ? "" : ", " + r.food), state);
            String warning = ui.avoidWarning(r.medicine, repo.avoidList(r.childId));
            if (!warning.isEmpty()) {
                ui.chip(card, warning, Ui.Tone.DANGER);
            }
        }
        ui.textButton(card, getString(R.string.all_reminders), start(ReminderListActivity.class));
    }

    private Dose heroOf(List<Dose> doses, long now) {
        List<NextDose.Slot> slots = new ArrayList<NextDose.Slot>();
        for (Dose d : doses) {
            slots.add(new NextDose.Slot(d.at, d.taken));
        }
        int index = NextDose.pick(slots, now);
        return index < 0 ? null : doses.get(index);
    }

    /** The most urgent dose in a tinted hero card, with the time left and a Mark taken button. */
    private void showNextDose(List<Dose> doses, String today, long now) {
        List<NextDose.Slot> slots = new ArrayList<NextDose.Slot>();
        for (Dose d : doses) {
            slots.add(new NextDose.Slot(d.at, d.taken));
        }
        int index = NextDose.pick(slots, now);
        if (index < 0) {
            return;
        }
        Dose dose = doses.get(index);
        Reminder r = dose.reminder;
        LinearLayout card = ui.card(content, R.drawable.bg_hero);
        TextView overline = new TextView(this, null, 0, R.style.Text_Section);
        overline.setText(getString(R.string.next_dose));
        card.addView(overline);
        TextView countdown = ui.add(card, new TextView(this, null, 0, R.style.Text_Hero),
                R.dimen.space_xs);
        countdown.setText(Texts.countdown(this, NextDose.parts(dose.at, now)));
        // The time left is the largest text on the card.
        countdown.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.text_countdown));
        ui.strong(card, r.childName + ": " + r.medicine).setTextColor(
                getResources().getColor(R.color.primary_dark));
        TextView detail = ui.body(card, Texts.time(this, dose.time)
                + (r.dose.isEmpty() ? "" : ", " + r.dose)
                + (r.food.isEmpty() ? "" : ", " + r.food));
        detail.setTextColor(getResources().getColor(R.color.primary_dark));
        String warning = ui.avoidWarning(r.medicine, repo.avoidList(r.childId));
        if (!warning.isEmpty()) {
            ui.chip(card, warning, Ui.Tone.DANGER);
        }
        Button mark = ui.pill(getString(R.string.mark_taken), true,
                markTaken(dose, today, dose.at - EARLY_MILLIS > now));
        mark.setCompoundDrawablesRelativeWithIntrinsicBounds(
                ui.tinted(R.drawable.ic_check, R.color.on_primary), null, null, null);
        mark.setCompoundDrawablePadding(ui.size(R.dimen.space_s));
        ui.add(card, mark, R.dimen.space_m, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    /** Records the dose with the existing logic; asks first when it is not due yet. */
    private View.OnClickListener markTaken(final Dose dose, final String today,
            final boolean early) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final Runnable record = new Runnable() {
                    @Override
                    public void run() {
                        MedicineReminders.markTaken(
                                MainActivity.this, dose.reminder.id, today, dose.time);
                        refresh();
                    }
                };
                if (early) {
                    confirm(getString(R.string.mark_early_q),
                            dose.reminder.childName + ": " + dose.reminder.medicine + "\n"
                                    + getString(R.string.mark_early_text),
                            getString(R.string.mark_taken), record);
                } else {
                    record.run();
                }
            }
        };
    }

    /** Overdue vaccinations stay visible: the summary line counts them. */
    private void showNextVaccine(String today) {
        List<Vaccination> all = new ArrayList<Vaccination>();
        for (Vaccination v : repo.allVaccinations()) {
            if (selectedChildId == 0 || v.childId == selectedChildId) {
                all.add(v);
            }
        }
        List<Vaccination> pending = VaccineSchedule.pending(all);
        StringBuilder detail = new StringBuilder();
        if (!pending.isEmpty()) {
            Vaccination next = pending.get(0);
            detail.append(next.childName).append(": ").append(next.name).append(", ")
                    .append(Dates.display(next.nextDue)).append('\n');
        }
        detail.append(getString(R.string.vaccine_based_on,
                Texts.vaccineSummary(this, all, today, 30)));
        ui.infoTile(content, R.drawable.ic_vaccine, 2, getString(R.string.next_vaccine),
                detail.toString(), start(VaccinationListActivity.class));
    }

    private void showAutoBackup() {
        boolean problem = !AutoBackup.error(this).isEmpty() || AutoBackup.isPaused(this);
        LinearLayout card = ui.card(content,
                problem ? R.drawable.bg_card_alert : R.drawable.bg_card_static);
        BackupStatus.describe(this, ui, card);
        ui.textButton(card, getString(R.string.open), start(AutoBackupActivity.class));
    }

    private void showBackupAge(String today) {
        String last = BackupActivity.lastBackup(this);
        if (!BackupAge.isDue(last, today)) {
            return;
        }
        long days = BackupAge.days(last, today);
        LinearLayout card = ui.card(content, R.drawable.bg_card_amber);
        ui.line(card, days < 0 ? getString(R.string.no_backup_yet)
                : Texts.plural(this, R.plurals.last_backup_days_ago, (int) days),
                getString(R.string.keep_copy_outside),
                ui.pill(getString(R.string.back_up), true, start(BackupActivity.class)));
    }

    private View.OnClickListener openChild(final long childId) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(intent(ChildActivity.class, CHILD_ID, childId));
            }
        };
    }

    private View.OnClickListener start(final Class<?> screen) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, screen));
            }
        };
    }

    private View.OnClickListener forChild(final String question, final Class<?> screen) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseSelectedOrAsk(question, new ChildChoice() {
                    @Override
                    public void chosen(long childId) {
                        startActivity(intent(screen, CHILD_ID, childId));
                    }
                });
            }
        };
    }
}
