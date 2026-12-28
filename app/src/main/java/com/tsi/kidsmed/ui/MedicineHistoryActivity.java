package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Avoid;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Medicine;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.TextMatch;

import java.util.List;

/** Every medicine recorded for a child, newest first. */
public class MedicineHistoryActivity extends BaseActivity {
    private EditText search;
    private LinearLayout results;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        search = ui.field(content, getString(R.string.search_medicine), Ui.TEXT, "");
        search.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0);
        results = ui.column();
        content.addView(results);
        Ui.onTextChanged(search, new Runnable() {
            @Override
            public void run() {
                refresh();
            }
        });
    }

    @Override
    void refresh() {
        Child child = repo.child(extra(CHILD_ID));
        if (child == null) {
            finish();
            return;
        }
        titles(getString(R.string.medicine_history), child.name);
        results.removeAllViews();
        List<Avoid> avoid = repo.avoidList(child.id);
        ui.safetyBox(results, child.allergies, avoid);
        List<Medicine> all = repo.medicineHistory(child.id);
        int shown = 0;
        for (Medicine m : all) {
            if (TextMatch.search(Ui.value(search), m.name, m.doctor, m.tamilNote)) {
                showMedicine(m, avoid);
                shown++;
            }
        }
        if (all.isEmpty()) {
            ui.emptyState(results, R.drawable.ic_medicine, getString(R.string.no_medicines),
                    getString(R.string.no_medicines_text));
        } else if (shown == 0) {
            ui.emptyState(results, R.drawable.ic_search, getString(R.string.no_match_medicines),
                    getString(R.string.try_medicine_doctor));
        }
    }

    private void showMedicine(final Medicine m, List<Avoid> avoid) {
        LinearLayout card = ui.card(results, m.name,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(intent(MedicineDetailActivity.class, ID, m.id));
                    }
                },
                m.doctor.isEmpty() ? Dates.display(m.visitDate)
                        : getString(R.string.dr_line, Dates.display(m.visitDate), m.doctor),
                MedicineFormActivity.summary(this, m), m.notes);
        ui.chip(card, Texts.value(this, m.type), Ui.Tone.INFO);
        ui.chip(card, m.bought ? getString(R.string.bought) : getString(R.string.not_bought),
                m.bought ? Ui.Tone.SUCCESS : Ui.Tone.WARNING);
        String warning = ui.avoidWarning(m.name, avoid);
        if (!warning.isEmpty()) {
            ui.chip(card, warning, Ui.Tone.DANGER);
        }
    }
}
