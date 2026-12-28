package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.Entry;

import java.util.ArrayList;
import java.util.List;

/** Everything that happened, grouped by year and month. */
public class TimelineActivity extends FilterActivity {
    private static final Entry.Kind[] KINDS = {null, Entry.Kind.VISIT, Entry.Kind.RECORD,
            Entry.Kind.VACCINE, Entry.Kind.PURCHASE};

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        titles(getString(R.string.health_timeline), null);
        addFilters(null, new String[] {getString(R.string.chip_all), getString(R.string.chip_visits),
                getString(R.string.chip_reports), getString(R.string.chip_vaccines), getString(R.string.chip_purchases)});
    }

    /** Opened from a child's page it is an ordinary screen with a back arrow. */
    @Override
    int tab() {
        return getIntent().hasExtra(CHILD_ID) ? -1 : 1;
    }

    @Override
    List<Entry> filter(List<Entry> entries, int chip) {
        List<Entry> result = new ArrayList<Entry>();
        for (Entry e : Entry.filter(entries, "", selectedChild(), KINDS[chip], false, null)) {
            // Medicines are part of their visit.
            if (e.kind != Entry.Kind.MEDICINE) {
                result.add(e);
            }
        }
        return result;
    }

    @Override
    void showEmpty(LinearLayout parent) {
        ui.emptyState(parent, R.drawable.ic_timeline, getString(R.string.nothing_yet),
                getString(R.string.nothing_yet_text), getString(R.string.add_visit_tile),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        chooseChild(getString(R.string.visit_for_whom), new ChildChoice() {
                            @Override
                            public void chosen(long childId) {
                                startActivity(intent(VisitFormActivity.class, CHILD_ID, childId));
                            }
                        });
                    }
                });
    }

    @Override
    void show(LinearLayout parent, List<Entry> entries) {
        String year = "";
        String month = "";
        for (Entry e : entries) {
            if (e.date.length() >= 4 && !e.date.startsWith(year + "-")) {
                year = e.date.substring(0, 4);
                ui.title(parent, year).setPadding(0, ui.size(R.dimen.space_l), 0, 0);
            }
            String title = Texts.monthTitle(this, e.date);
            if (!title.equals(month)) {
                month = title;
                ui.section(parent, month);
            }
            EntryRows.add(this, parent, e);
        }
    }
}
