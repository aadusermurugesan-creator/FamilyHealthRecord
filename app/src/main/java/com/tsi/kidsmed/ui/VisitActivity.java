package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import android.view.View;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Avoid;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Medicine;
import com.tsi.kidsmed.data.Models.Purchase;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.data.Repo;
import com.tsi.kidsmed.logic.Dates;

import java.util.List;

/** A visit with its prescription photos, medicines and pharmacy purchases. */
public class VisitActivity extends PhotoActivity {
    @Override
    void refresh() {
        final Visit visit = repo.visit(extra(VISIT_ID));
        Child child = visit == null ? null : repo.child(visit.childId);
        if (child == null) {
            finish();
            return;
        }
        titles(getString(R.string.visit_title, Dates.display(visit.date)), child.name
                + (visit.doctor.isEmpty() ? "" : com.tsi.kidsmed.logic.HeaderText.SEPARATOR + visit.doctor));
        content.removeAllViews();
        ui.inputs.clear();
        List<Avoid> avoid = repo.avoidList(child.id);
        ui.safetyBox(content, child.allergies, avoid);
        LinearLayout details = ui.card(content, (View.OnClickListener) null);
        ui.headline(details, visit.hospital, getString(R.string.options_for, visit.hospital),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        editDeleteSheet(visit.hospital,
                                intent(VisitFormActivity.class, VISIT_ID, extra(VISIT_ID))
                                        .putExtra(ID, 0L));
                    }
                });
        ui.detail(details, getString(R.string.doctor), visit.doctor);
        ui.detail(details, getString(R.string.symptoms), visit.symptoms);
        ui.detail(details, getString(R.string.treatment), visit.treatment);

        ui.section(content, getString(R.string.prescription_photos));
        thumbnails(content, Repo.PRESCRIPTION, visit.id);
        photoButtons(content, Repo.PRESCRIPTION, new Owner() {
            @Override
            public long id() {
                return visit.id;
            }
        });

        showMedicines(visit.id, avoid);
        showPurchases(visit.id);
    }

    private void showMedicines(long visitId, List<Avoid> avoid) {
        ui.section(content, getString(R.string.prescribed_medicines));
        int missing = 0;
        List<Medicine> medicines = repo.medicines(visitId);
        for (final Medicine m : medicines) {
            LinearLayout card = ui.card(content, m.name,
                    open(MedicineDetailActivity.class, m.id),
                    MedicineFormActivity.summary(this, m), m.notes);
            ui.chip(card, Texts.value(this, m.type), Ui.Tone.INFO);
            String warning = ui.avoidWarning(m.name, avoid);
            if (!warning.isEmpty()) {
                ui.chip(card, warning, Ui.Tone.DANGER);
            }
            CheckBox bought = ui.checkBox(card, getString(R.string.bought), m.bought);
            // The list is rebuilt from the database, so no view state is kept for this box.
            bought.setId(View.NO_ID);
            bought.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton button, boolean checked) {
                    repo.setBought(m.id, checked);
                    refresh();
                }
            });
            missing += m.bought ? 0 : 1;
        }
        if (medicines.isEmpty()) {
            ui.emptyState(content, R.drawable.ic_medicine, getString(R.string.no_medicines_recorded),
                    getString(R.string.add_each_medicine));
        } else if (missing > 0) {
            ui.chip(content, getString(R.string.not_bought_count, missing), Ui.Tone.WARNING);
        }
        ui.primary(content, getString(R.string.add_medicine), open(MedicineFormActivity.class, 0));
    }

    private void showPurchases(long visitId) {
        ui.section(content, getString(R.string.pharmacy_purchases));
        List<Purchase> purchases = repo.purchases(visitId);
        for (Purchase p : purchases) {
            LinearLayout card = ui.card(content, getString(R.string.purchased_on, Dates.display(p.date)),
                    open(PurchaseFormActivity.class, p.id), p.note);
            thumbnails(card, Repo.PURCHASE, p.id);
        }
        if (purchases.isEmpty()) {
            ui.secondary(content, getString(R.string.no_purchases));
        }
        ui.secondaryButton(content, getString(R.string.add_purchase),
                open(PurchaseFormActivity.class, 0));
    }

    private View.OnClickListener open(final Class<?> screen, final long id) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(intent(screen, VISIT_ID, extra(VISIT_ID)).putExtra(ID, id));
            }
        };
    }
}
