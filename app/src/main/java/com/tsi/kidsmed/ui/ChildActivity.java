package com.tsi.kidsmed.ui;

import android.content.Intent;
import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.logic.HeaderText;
import com.tsi.kidsmed.logic.Words;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Avoid;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.data.Models.Vaccination;
import com.tsi.kidsmed.logic.VaccineSchedule;
import com.tsi.kidsmed.logic.Dates;

import java.util.List;

/** One family member's dashboard. */
public class ChildActivity extends BaseActivity {
    @Override
    void refresh() {
        final Child child = repo.child(extra(CHILD_ID));
        if (child == null) {
            finish();
            return;
        }
        String today = Dates.today();
        List<Visit> visitList = repo.visits(child.id);
        int visits = visitList.size();
        int medicines = repo.medicineHistory(child.id).size();
        int due = 0;
        String nextDue = "";
        for (Vaccination v : VaccineSchedule.pending(repo.vaccinations(child.id))) {
            if (!v.nextDue.isEmpty() && v.nextDue.compareTo(Dates.addDays(today, 30)) <= 0) {
                due++;
            }
            if (nextDue.isEmpty() && !v.nextDue.isEmpty()) {
                nextDue = v.nextDue;
            }
        }
        int reminders = 0;
        for (Reminder r : repo.reminders()) {
            if (r.childId == child.id && !r.paused && r.end.compareTo(today) >= 0) {
                reminders++;
            }
        }
        int files = repo.records(child.id).size();

        // Header: "<Name>'s health", the age and counts, and the edit pencil.
        Words words = new AppWords(this);
        clearHeaderActions();
        String memberLine = HeaderText.memberLine(words, child.dob, today, visits, due);
        if (!child.relationship.isEmpty()) {
            memberLine = Texts.value(this, child.relationship) + HeaderText.SEPARATOR
                    + memberLine;
        }
        titles(HeaderText.memberTitle(words, child.name), memberLine);
        headerAction(R.drawable.ic_edit, getString(R.string.edit_member),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(intent(ChildFormActivity.class, CHILD_ID, child.id)
                                .putExtra(ID, child.id));
                    }
                });
        content.removeAllViews();
        offerAutoBackup();
        List<Avoid> avoidList = repo.avoidList(child.id);
        showSafetyStrip(child, avoidList);

        ui.section(content, getString(R.string.records_section));
        Ui.Tile vaccines = new Ui.Tile(R.drawable.ic_vaccine,
                getString(R.string.vaccinations_injections),
                nextDue.isEmpty() ? getString(R.string.none_due)
                        : getString(R.string.next_colon, Dates.display(nextDue)), 2,
                open(VaccinationListActivity.class, 0));
        if (due > 0) {
            vaccines.pill = Texts.plural(this, R.plurals.due_count, due);
        }
        ui.tiles(content,
                new Ui.Tile(R.drawable.ic_hospital, getString(R.string.hospital_visits),
                        Texts.plural(this, R.plurals.visits_count, visits), 4,
                        open(VisitListActivity.class, 0)),
                new Ui.Tile(R.drawable.ic_medicine, getString(R.string.medicines_title),
                        Texts.plural(this, R.plurals.medicines_recorded, medicines), 3,
                        open(MedicineHistoryActivity.class, 0)),
                vaccines,
                new Ui.Tile(R.drawable.ic_bell, getString(R.string.medicine_reminders),
                        Texts.plural(this, R.plurals.active_count, reminders), 0,
                        open(ReminderListActivity.class, 0)),
                new Ui.Tile(R.drawable.ic_upload, getString(R.string.reports_photos),
                        Texts.plural(this, R.plurals.files_count, files), 1,
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                startActivity(intent(ReportsActivity.class, CHILD_ID,
                                        child.id));
                            }
                        }),
                new Ui.Tile(R.drawable.ic_emergency, getString(R.string.emergency_card), null, 0,
                        open(EmergencyActivity.class, 0)));

        // The summary a doctor can read, right under the record tiles.
        ui.primary(content, getString(R.string.share_pdf_doctor), open(ShareActivity.class, 0))
                .setCompoundDrawablesRelativeWithIntrinsicBounds(
                        ui.tinted(R.drawable.ic_share, R.color.on_primary), null, null, null);

        ui.linkEnd(content, getString(R.string.dose_history), open(DoseHistoryActivity.class, 0));

        // Last visit: only when one is recorded.
        if (!visitList.isEmpty()) {
            final Visit last = visitList.get(0);
            ui.section(content, getString(R.string.last_visit));
            LinearLayout card = ui.card(content, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(intent(VisitActivity.class, VISIT_ID, last.id));
                }
            });
            ui.strong(card, last.hospital.isEmpty()
                    ? getString(R.string.visit_default_title) : last.hospital);
            ui.secondary(card, Dates.display(last.date)
                    + (last.doctor.isEmpty() ? "" : HeaderText.SEPARATOR + last.doctor));
        }

        showAvoidList(avoidList);

        ui.section(content, getString(R.string.profile));
        LinearLayout profile = ui.card(content, (View.OnClickListener) null);
        ui.headline(profile, child.name, getString(R.string.options_for, child.name),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        editDeleteSheet(child.name, intent(ChildFormActivity.class, CHILD_ID,
                                child.id).putExtra(ID, child.id));
                    }
                });
        ui.detail(profile, getString(R.string.relationship),
                child.relationship.isEmpty()
                ? getString(R.string.value_not_set) : Texts.value(this, child.relationship));
        ui.detail(profile, getString(R.string.dob), Dates.display(child.dob));
        ui.detail(profile, getString(R.string.gender), Texts.value(this, child.gender));
        ui.detail(profile, getString(R.string.blood_group), Texts.value(this, child.bloodGroup));
        ui.detail(profile, getString(R.string.height), child.height.isEmpty() ? ""
                : getString(R.string.cm_value, child.height));
        ui.detail(profile, getString(R.string.weight), child.weight.isEmpty() ? ""
                : getString(R.string.kg_value, child.weight));
        ui.detail(profile, getString(R.string.medical_history), child.history);
        showInsurance(child);
    }

    /** Optional insurance details; when none are recorded, only a quiet link to add them. */
    private void showInsurance(final Child child) {
        final View.OnClickListener edit = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(intent(ChildFormActivity.class, CHILD_ID, child.id)
                        .putExtra(ID, child.id));
            }
        };
        if (!child.hasInsurance()) {
            ui.linkEnd(content, getString(R.string.add_insurance), edit);
            return;
        }
        ui.section(content, getString(R.string.insurance));
        LinearLayout card = ui.card(content, edit);
        ui.detail(card, getString(R.string.ins_provider), child.insProvider);
        ui.detail(card, getString(R.string.ins_policy), child.insPolicy);
        ui.detail(card, getString(R.string.ins_holder), child.insHolder);
        if (!child.insValidTill.isEmpty()) {
            boolean expired = child.insValidTill.compareTo(Dates.today()) < 0;
            ui.detail(card, getString(R.string.ins_valid), Dates.display(child.insValidTill)
                    + (expired ? " (" + getString(R.string.ins_expired) + ")" : ""));
        }
        ui.detail(card, getString(R.string.ins_notes), child.insNotes);
        if (!child.insHelpline.isEmpty()) {
            ui.detail(card, getString(R.string.ins_helpline), child.insHelpline);
            ui.secondaryButton(card, getString(R.string.call_helpline),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            EmergencyCardView.dial(ChildActivity.this, child.insHelpline);
                        }
                    });
        }
    }

    /**
     * The safety strip: blood group, allergies and medicines to avoid in white sub-cards, with a
     * pencil to edit them. Red is used only when something is recorded; the strip never says that
     * anything is safe. It scrolls with the page (as in the design).
     */
    private void showSafetyStrip(final Child child, List<Avoid> avoidList) {
        boolean recorded = !child.allergies.isEmpty() || !avoidList.isEmpty();
        LinearLayout strip = ui.column();
        strip.setBackgroundResource(recorded ? R.drawable.bg_banner_danger
                : R.drawable.bg_card_static);
        int pad = ui.size(R.dimen.space_m);
        strip.setPadding(pad, pad, pad, pad);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView warning = new ImageView(this);
        warning.setImageResource(R.drawable.ic_warning);
        warning.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        warning.setColorFilter(getResources().getColor(
                recorded ? R.color.danger : R.color.text_secondary));
        top.addView(warning, new LinearLayout.LayoutParams(
                ui.size(R.dimen.icon), ui.size(R.dimen.icon)));
        TextView title = new TextView(this, null, 0, R.style.Text_Strong);
        title.setText(getString(R.string.safety_information));
        title.setTextColor(getResources().getColor(
                recorded ? R.color.danger_label : R.color.text));
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        titleParams.leftMargin = ui.size(R.dimen.space_s);
        top.addView(title, titleParams);
        top.addView(ui.overflowButtonIcon(R.drawable.ic_edit, getString(R.string.edit_safety),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(intent(ChildFormActivity.class, CHILD_ID, child.id)
                                .putExtra(ID, child.id));
                    }
                }));
        strip.addView(top);
        subCard(strip, getString(R.string.cap_blood), Texts.value(this, child.bloodGroup), false);
        subCard(strip, getString(R.string.cap_allergies), child.allergies.isEmpty()
                ? getString(R.string.none_recorded_lower) : child.allergies,
                !child.allergies.isEmpty());
        StringBuilder avoid = new StringBuilder();
        for (Avoid a : avoidList) {
            if (avoid.length() > 0) {
                avoid.append('\n');
            }
            avoid.append(Ui.describe(a));
        }
        subCard(strip, getString(R.string.cap_avoid), avoidList.isEmpty()
                ? getString(R.string.avoid_list_empty) : avoid.toString(), !avoidList.isEmpty());
        ui.add(content, strip, R.dimen.space_m, LinearLayout.LayoutParams.MATCH_PARENT);
    }

    /** A white card with a small capital label and the value under it. */
    private void subCard(LinearLayout strip, String label, String value, boolean red) {
        LinearLayout card = ui.column();
        card.setBackgroundResource(R.drawable.bg_card_white_inner);
        int pad = ui.size(R.dimen.space_m);
        card.setPadding(pad, ui.size(R.dimen.space_s), pad, ui.size(R.dimen.space_s));
        ui.overline(card, label, red ? R.color.danger_label : R.color.text_secondary);
        TextView text = ui.strong(card, value);
        if (red) {
            text.setTextColor(getResources().getColor(R.color.danger));
        }
        ui.add(strip, card, R.dimen.space_s, LinearLayout.LayoutParams.MATCH_PARENT);
    }

    /** The list of medicines to avoid can be changed from here. */
    private void showAvoidList(List<Avoid> avoidList) {
        ui.section(content, getString(R.string.avoid_section));
        LinearLayout box = ui.card(content, (View.OnClickListener) null);
        for (Avoid avoid : avoidList) {
            TextView row = ui.body(box, Ui.describe(avoid));
            row.setBackgroundResource(R.drawable.bg_row);
            row.setMinHeight(ui.size(R.dimen.touch));
            row.setGravity(Gravity.CENTER_VERTICAL);
            int pad = ui.size(R.dimen.space_m);
            row.setPadding(pad, pad, pad, pad);
            row.setOnClickListener(open(AvoidFormActivity.class, avoid.id));
            row.setFocusable(true);
        }
        if (avoidList.isEmpty()) {
            ui.secondary(box, getString(R.string.avoid_list_empty));
        }
        ui.secondaryButton(box, getString(R.string.add_avoid), open(AvoidFormActivity.class, 0));
    }

    private View.OnClickListener open(final Class<?> screen, final long id) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(intent(screen, CHILD_ID, extra(CHILD_ID)).putExtra(ID, id));
            }
        };
    }
}
