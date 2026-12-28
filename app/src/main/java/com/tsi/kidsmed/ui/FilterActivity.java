package com.tsi.kidsmed.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Catalog;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.logic.Entry;

import java.util.ArrayList;
import java.util.List;

/** Common part of timeline, reports and search: child filter, chips, text box and results. */
public abstract class FilterActivity extends BaseActivity {
    /** Keeps scrolling smooth; the user is asked to narrow the search beyond this. */
    private static final int MAX_ROWS = 100;

    private final List<Long> childIds = new ArrayList<Long>();
    private Spinner childSpinner;
    private EditText search;
    private LinearLayout results;
    private List<Entry> all = new ArrayList<Entry>();
    private int chip;

    /** Adds the filter controls; call at the end of onCreate. */
    void addFilters(String searchHint, String[] chips) {
        List<Child> children = repo.children();
        String[] names = new String[children.size() + 1];
        names[0] = getString(R.string.all_family);
        String selected = names[0];
        childIds.add(0L);
        for (int i = 0; i < children.size(); i++) {
            names[i + 1] = children.get(i).name;
            childIds.add(children.get(i).id);
        }
        if (searchHint != null) {
            search = ui.field(content, searchHint, Ui.TEXT, "");
            search.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0);
            Ui.onTextChanged(search, new Runnable() {
                @Override
                public void run() {
                    showResults();
                }
            });
        }
        childSpinner = ui.spinner(content, getString(R.string.family_member), names, selected);
        int position = childIds.indexOf(extra(CHILD_ID));
        if (position > 0) {
            childSpinner.setSelection(position);
        }
        childSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int which, long id) {
                showResults();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });
        ui.filterChips(content, chips, chip, new Ui.Selection() {
            @Override
            public void selected(int index) {
                chip = index;
                showResults();
            }
        });
        results = ui.column();
        content.addView(results);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            chip = state.getInt("chip");
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("chip", chip);
    }

    @Override
    void refresh() {
        all = Catalog.load(this, repo);
        showResults();
    }

    long selectedChild() {
        int position = childSpinner.getSelectedItemPosition();
        return position > 0 && position < childIds.size() ? childIds.get(position) : 0;
    }

    String query() {
        return search == null ? "" : Ui.value(search);
    }

    private void showResults() {
        if (results == null) {
            return;
        }
        results.removeAllViews();
        List<Entry> matches = filter(all, chip);
        if (matches.isEmpty()) {
            showEmpty(results);
            return;
        }
        boolean cut = matches.size() > MAX_ROWS;
        show(results, cut ? matches.subList(0, MAX_ROWS) : matches);
        if (cut) {
            ui.secondary(results, getString(R.string.showing_newest, MAX_ROWS, matches.size()));
        }
    }

    /** Entries to list for the selected chip. */
    abstract List<Entry> filter(List<Entry> entries, int chip);

    abstract void showEmpty(LinearLayout parent);

    void show(LinearLayout parent, List<Entry> entries) {
        for (Entry entry : entries) {
            EntryRows.add(this, parent, entry);
        }
    }
}
