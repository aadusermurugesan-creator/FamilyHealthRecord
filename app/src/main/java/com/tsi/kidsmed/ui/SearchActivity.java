package com.tsi.kidsmed.ui;

import android.os.Bundle;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.logic.Entry;

import java.util.List;

/** One search across documents, medicines, visits and vaccinations. */
public class SearchActivity extends FilterActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        titles(getString(R.string.search_records_title), null);
        addFilters(getString(R.string.search_hint),
                new String[] {getString(R.string.chip_all), getString(R.string.reports_photos_title), getString(R.string.chip_medicines),
                        getString(R.string.chip_visits), getString(R.string.chip_vaccines)});
        ui.secondary(content, getString(R.string.search_note));
    }

    @Override
    List<Entry> filter(List<Entry> entries, int chip) {
        Entry.Kind kind = chip == 2 ? Entry.Kind.MEDICINE
                : chip == 3 ? Entry.Kind.VISIT : chip == 4 ? Entry.Kind.VACCINE : null;
        return Entry.filter(entries, query(), selectedChild(), kind, chip == 1, null);
    }

    @Override
    void showEmpty(LinearLayout parent) {
        ui.emptyState(parent, R.drawable.ic_search, getString(R.string.no_matches),
                getString(R.string.no_matches_text));
    }
}
