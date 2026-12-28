package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.MonthGrouper;
import com.tsi.kidsmed.logic.TextMatch;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Visits grouped by month, with search by symptom, doctor or medicine. */
public class VisitListActivity extends BaseActivity {
    private EditText search;
    private LinearLayout results;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Child child = repo.child(extra(CHILD_ID));
        titles(getString(R.string.hospital_visits), child == null ? null : child.name);
        ui.primary(content, getString(R.string.add_visit_tile), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(intent(VisitFormActivity.class, CHILD_ID, extra(CHILD_ID)));
            }
        });
        search = ui.field(content, getString(R.string.search_visits), Ui.TEXT, "");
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
        results.removeAllViews();
        List<Visit> all = repo.visits(extra(CHILD_ID));
        List<Visit> matches = new ArrayList<Visit>();
        for (Visit v : all) {
            if (TextMatch.search(Ui.value(search),
                    v.symptoms, v.doctor, v.medicineNames, v.hospital, v.treatment)) {
                matches.add(v);
            }
        }
        if (all.isEmpty()) {
            ui.emptyState(results, R.drawable.ic_hospital, getString(R.string.no_visits),
                    getString(R.string.no_visits_text));
        } else if (matches.isEmpty()) {
            ui.emptyState(results, R.drawable.ic_search, getString(R.string.no_match_visits),
                    getString(R.string.try_symptom));
        }
        for (Map.Entry<String, List<Visit>> month : MonthGrouper.group(matches).entrySet()) {
            ui.section(results,
                    Texts.monthTitle(this, month.getValue().get(0).date()));
            for (Visit v : month.getValue()) {
                showVisit(v);
            }
        }
    }

    private void showVisit(final Visit v) {
        LinearLayout card = ui.card(results, new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startActivity(intent(VisitActivity.class, VISIT_ID, v.id));
            }
        });
        ui.secondary(card, Dates.display(v.date));
        ui.strong(card, v.hospital);
        if (!v.doctor.isEmpty()) {
            ui.body(card, getString(R.string.doctor_line, v.doctor));
        }
        if (!v.symptoms.isEmpty()) {
            Ui.maxLines(ui.body(card, v.symptoms), 3);
        }
        if (!v.medicineNames.isEmpty()) {
            Ui.maxLines(ui.secondary(card, getString(R.string.medicines_line, v.medicineNames)), 3);
        }
    }
}
