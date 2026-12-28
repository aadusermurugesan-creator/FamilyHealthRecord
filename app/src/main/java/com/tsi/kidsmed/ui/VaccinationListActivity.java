package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import android.view.View;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Vaccination;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.HeaderText;
import com.tsi.kidsmed.logic.VaccineSchedule;

import java.util.ArrayList;
import java.util.List;

/** Overdue and upcoming doses, for one child or (without a child id) for all children. */
public class VaccinationListActivity extends BaseActivity {
    private static final int SOON_DAYS = 30;

    /** How a pending follow-up is labelled. */
    enum Status {
        OVERDUE(R.string.overdue, Ui.Tone.DANGER),
        TODAY(R.string.due_today, Ui.Tone.WARNING),
        SOON(R.string.due_soon, Ui.Tone.WARNING),
        LATER(R.string.upcoming, Ui.Tone.NEUTRAL);

        final int label;
        final Ui.Tone tone;

        Status(int label, Ui.Tone tone) {
            this.label = label;
            this.tone = tone;
        }

        static Status of(String nextDue, String today) {
            VaccineSchedule.Status status = VaccineSchedule.status(nextDue, today);
            if (status == VaccineSchedule.Status.OVERDUE) {
                return OVERDUE;
            }
            if (status == VaccineSchedule.Status.DUE_TODAY) {
                return TODAY;
            }
            return VaccineSchedule.dueSoon(nextDue, today, SOON_DAYS) ? SOON : LATER;
        }
    }

    @Override
    void refresh() {
        final long childId = extra(CHILD_ID);
        Child child = childId == 0 ? null : repo.child(childId);
        content.removeAllViews();
        if (!Permissions.notificationsAllowed(this)) {
            LinearLayout banner = ui.banner(content, false);
            ui.strong(banner, getString(R.string.notifications_off_banner));
        }
        List<Vaccination> records = childId == 0
                ? repo.allVaccinations() : repo.vaccinations(childId);
        // Header: "Vaccination tracker", with how many are due soon (overdue ones count too).
        int soon = 0;
        String todayNow = Dates.today();
        for (Vaccination v : VaccineSchedule.pending(records)) {
            if (Status.of(v.nextDue, todayNow) != Status.LATER) {
                soon++;
            }
        }
        String line = soon > 0 ? getString(R.string.due_soon_line, soon)
                : getString(R.string.all_up_to_date);
        titles(getString(R.string.vaccination_tracker),
                child == null ? line : child.name + HeaderText.SEPARATOR + line);
        if (childId != 0 || !records.isEmpty()) {
            ui.primary(content, getString(R.string.add_vaccination_injection),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (childId != 0) {
                                startActivity(intent(VaccinationFormActivity.class, CHILD_ID,
                                        childId));
                                return;
                            }
                            chooseChild(getString(R.string.vaccination_for_whom),
                                    new ChildChoice() {
                                        @Override
                                        public void chosen(long id) {
                                            startActivity(intent(VaccinationFormActivity.class,
                                                    CHILD_ID, id));
                                        }
                                    });
                        }
                    });
        }
        List<Vaccination> pending = VaccineSchedule.pending(records);
        List<Vaccination> overdue = new ArrayList<Vaccination>();
        List<Vaccination> upcoming = new ArrayList<Vaccination>();
        String today = Dates.today();
        for (Vaccination v : pending) {
            (Status.of(v.nextDue, today) == Status.OVERDUE ? overdue : upcoming).add(v);
        }
        ui.statusCard(content, getString(R.string.vaccination_status),
                Texts.vaccineSummary(this, records, today, SOON_DAYS),
                getString(R.string.refers_recorded), null);
        if (!pending.isEmpty()) {
            Vaccination next = pending.get(0);
            ui.section(content, getString(R.string.next_due));
            ui.row(content, 0, R.drawable.ic_calendar, next.name,
                    next.childName + "\n" + Dates.display(next.nextDue), edit(next));
        }
        if (records.isEmpty()) {
            // One primary action: for a single member add the first vaccination, for the family
            // choose a member first.
            ui.emptyState(content, R.drawable.ic_vaccine, getString(R.string.no_vaccinations),
                    childId == 0 ? getString(R.string.no_vaccinations_all)
                            : getString(R.string.no_vaccinations_one),
                    getString(R.string.add_vaccination), new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (childId != 0) {
                                startActivity(intent(VaccinationFormActivity.class, CHILD_ID,
                                        childId));
                                return;
                            }
                            chooseChild(getString(R.string.vaccination_for_whom),
                                    new ChildChoice() {
                                        @Override
                                        public void chosen(long id) {
                                            startActivity(intent(VaccinationFormActivity.class,
                                                    CHILD_ID, id));
                                        }
                                    });
                        }
                    });
            return;
        }
        showDue(getString(R.string.overdue), overdue, today);
        showDue(getString(R.string.due_today_upcoming), upcoming, today);
        {
            ui.section(content, getString(R.string.vaccination_history));
            for (Vaccination v : records) {
                LinearLayout card = ui.card(content,
                        (childId == 0 ? v.childName + HeaderText.SEPARATOR : "")
                                + getString(R.string.dose_title, v.name, v.doseNumber),
                        edit(v), getString(R.string.given_on, Dates.display(v.dateGiven)),
                        v.nextDue.isEmpty() ? ""
                                : getString(R.string.next_due_on, Dates.display(v.nextDue)),
                        v.notes);
                if (!isPending(v, pending)) {
                    ui.chip(card, getString(R.string.done), Ui.Tone.SUCCESS);
                } else {
                    Status status = Status.of(v.nextDue, today);
                    ui.chip(card, getString(status.label), status.tone);
                }
            }
        }
    }

    private static boolean isPending(Vaccination record, List<Vaccination> pending) {
        for (Vaccination v : pending) {
            if (v.id == record.id) {
                return true;
            }
        }
        return false;
    }

    private void showDue(String heading, List<Vaccination> list, String today) {
        ui.section(content, heading);
        if (list.isEmpty()) {
            ui.secondary(content, getString(R.string.nothing_recorded_here));
        }
        for (final Vaccination v : list) {
            LinearLayout card = ui.card(content, getString(R.string.after_dose, v.name, v.doseNumber),
                    edit(v), v.childName, getString(R.string.due_on, Dates.display(v.nextDue)));
            Status status = Status.of(v.nextDue, today);
            ui.chip(card, getString(status.label), status.tone);
            ui.secondaryButton(card, getString(R.string.record_next_dose), new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    startActivity(intent(VaccinationFormActivity.class, CHILD_ID, v.childId)
                            .putExtra("name", v.name)
                            .putExtra("dose", v.doseNumber + 1));
                }
            });
        }
    }

    private View.OnClickListener edit(final Vaccination v) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startActivity(intent(VaccinationFormActivity.class, ID, v.id));
            }
        };
    }
}
