package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.logic.Entry;

import java.util.List;

/** Uploaded documents and every other record that has photos. */
public class ReportsActivity extends FilterActivity {
    static final String[] TYPES = {"Lab report", "Scan", "Prescription", "Bill", "Other"};

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        titles(getString(R.string.reports_photos_title), null);
        ui.primary(content, getString(R.string.add_record), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseChild(getString(R.string.record_for_whom), new ChildChoice() {
                    @Override
                    public void chosen(long childId) {
                        startActivity(intent(RecordFormActivity.class, CHILD_ID, childId));
                    }
                });
            }
        });
        String[] chips = new String[TYPES.length + 2];
        chips[0] = getString(R.string.chip_all);
        for (int i = 0; i < TYPES.length; i++) {
            chips[i + 1] = Texts.value(this, TYPES[i]);
        }
        chips[chips.length - 1] = getString(R.string.value_vaccination_type);
        addFilters(getString(R.string.search_reports_hint), chips);
    }

    @Override
    int tab() {
        return 2;
    }

    @Override
    List<Entry> filter(List<Entry> entries, int chip) {
        String type = chip == 0 ? null
                : chip <= TYPES.length ? TYPES[chip - 1] : "Vaccination";
        return Entry.filter(entries, query(), selectedChild(), null, true, type);
    }

    @Override
    void showEmpty(LinearLayout parent) {
        ui.emptyState(parent, R.drawable.ic_reports, getString(R.string.no_reports),
                getString(R.string.no_reports_text), getString(R.string.upload_report),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        chooseChild(getString(R.string.record_for_whom), new ChildChoice() {
                            @Override
                            public void chosen(long childId) {
                                startActivity(intent(RecordFormActivity.class, CHILD_ID, childId));
                            }
                        });
                    }
                });
    }
}
