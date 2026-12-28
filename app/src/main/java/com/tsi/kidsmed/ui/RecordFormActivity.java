package com.tsi.kidsmed.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Record;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.data.Repo;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.Validator;

import java.util.ArrayList;
import java.util.List;

/** Add or edit an uploaded medical record with its photos or PDFs. */
public class RecordFormActivity extends PhotoActivity {
    private Record record;
    private List<Child> children;
    private final List<Long> visitIds = new ArrayList<Long>();
    private Spinner childSpinner, typeSpinner, visitSpinner;
    private EditText title, date, description;
    private LinearLayout files;
    private Button delete;
    /** Kept apart from the spinner, whose options change with the child. */
    private long visitId;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        long id = state != null ? state.getLong("record_id") : extra(ID);
        record = id == 0 ? new Record() : repo.record(id);
        children = repo.children();
        if (record == null || children.isEmpty()) {
            finish();
            return;
        }
        if (id == 0) {
            record.childId = extra(CHILD_ID);
            record.date = Dates.today();
        }
        visitId = record.visitId;
        titles(id == 0 ? getString(R.string.add_record_title) : getString(R.string.edit_record_title), null);

        ui.section(content, getString(R.string.report_file));
        files = ui.column();
        content.addView(files);
        final Owner owner = new Owner() {
            @Override
            public long id() {
                return save() ? record.id : 0;
            }
        };
        ui.outlinedActions(content,
                new Ui.Tile(R.drawable.ic_camera, getString(R.string.take_photo),
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                takePhoto(Repo.RECORD, owner);
                            }
                        }),
                new Ui.Tile(R.drawable.ic_gallery, getString(R.string.upload_gallery),
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                pickImages(Repo.RECORD, owner);
                            }
                        }));
        ui.textButton(content, getString(R.string.choose_pdf), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickPdf(Repo.RECORD, owner);
            }
        });
        ui.secondary(content, getString(R.string.saves_first));

        ui.section(content, getString(R.string.details));
        LinearLayout form = ui.card(content, (View.OnClickListener) null);
        String[] names = new String[children.size()];
        int selected = 0;
        for (int i = 0; i < names.length; i++) {
            names[i] = children.get(i).name;
            if (children.get(i).id == record.childId) {
                selected = i;
            }
        }
        childSpinner = ui.spinner(form, getString(R.string.family_member), names, names[selected]);
        // Names can repeat, so select by position.
        childSpinner.setSelection(selected);
        typeSpinner = ui.choice(form, getString(R.string.document_type), ReportsActivity.TYPES, record.type);
        // A title that was filled in from the type is shown as empty again, as it was typed.
        title = ui.field(form, getString(R.string.title_field), Ui.TEXT,
                record.title.equals(record.type) ? "" : record.title);
        date = ui.dateField(form, getString(R.string.report_date_required), record.date);
        description = ui.field(form, getString(R.string.description_optional), Ui.MULTILINE, record.description);
        visitSpinner = ui.spinner(form, getString(R.string.linked_visit_optional),
                new String[] {getString(R.string.not_linked)}, getString(R.string.not_linked));
        // Its value is tracked through visitId instead.
        visitSpinner.setId(View.NO_ID);
        ui.inputs.remove(visitSpinner);
        showVisits();
        childSpinner.setOnItemSelectedListener(new SimpleSelection() {
            @Override
            void selected(int position) {
                showVisits();
            }
        });
        visitSpinner.setOnItemSelectedListener(new SimpleSelection() {
            @Override
            void selected(int position) {
                visitId = visitIds.get(position);
            }
        });

        ui.primary(dockBar(), getString(R.string.save), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (save()) {
                    finish();
                }
            }
        });
        deleteButton = delete = ui.destructive(content, getString(R.string.delete_record), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirm(getString(R.string.delete_record_q), getString(R.string.files_deleted), getString(R.string.delete),
                        new Runnable() {
                            @Override
                            public void run() {
                                repo.deleteRecord(record.id);
                                finish();
                            }
                        });
            }
        });
        showDelete();
        trackChanges();
        // Re-apply the choices made before recreation only now, so that they still count as
        // unsaved changes.
        if (state != null) {
            childSpinner.setSelection(
                    Math.min(state.getInt("child_position"), children.size() - 1));
            visitId = state.getLong("visit_link");
            showVisits();
        }
    }

    private abstract static class SimpleSelection implements AdapterView.OnItemSelectedListener {
        abstract void selected(int position);

        @Override
        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            selected(position);
        }

        @Override
        public void onNothingSelected(AdapterView<?> parent) { }
    }

    private Child child() {
        return children.get(Math.max(0, childSpinner.getSelectedItemPosition()));
    }

    /** Offers the chosen child's visits, keeping the current link if it belongs to them. */
    private void showVisits() {
        List<String> labels = new ArrayList<String>();
        visitIds.clear();
        visitIds.add(0L);
        labels.add(getString(R.string.not_linked));
        for (Visit v : repo.visits(child().id)) {
            visitIds.add(v.id);
            labels.add(Dates.display(v.date) + " " + v.hospital);
        }
        int position = Math.max(0, visitIds.indexOf(visitId));
        visitId = visitIds.get(position);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        visitSpinner.setAdapter(adapter);
        visitSpinner.setSelection(position);
    }

    @Override
    String extraFormValue() {
        return String.valueOf(visitId);
    }

    private boolean save() {
        Child child = child();
        boolean valid = new FormCheck()
                .field(date, Validator.pastDate(Ui.date(date), R.string.date, Dates.today(), child.dob))
                .ok();
        if (!valid) {
            return false;
        }
        // The child may have changed since the visit list was shown.
        showVisits();
        record.childId = child.id;
        record.visitId = visitId;
        record.type = ReportsActivity.TYPES[typeSpinner.getSelectedItemPosition()];
        record.title = Ui.value(title).isEmpty() ? record.type : Ui.value(title);
        record.date = Ui.date(date);
        record.description = Ui.value(description);
        repo.save(record);
        trackChanges();
        showDelete();
        return true;
    }

    private void showDelete() {
        delete.setVisibility(record.id == 0 ? View.GONE : View.VISIBLE);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (record != null) {
            state.putLong("record_id", record.id);
            state.putLong("visit_link", visitId);
            if (childSpinner != null) {
                state.putInt("child_position", childSpinner.getSelectedItemPosition());
            }
        }
    }

    @Override
    void refresh() {
        if (files != null && record != null) {
            showDelete();
            files.removeAllViews();
            thumbnails(files, Repo.RECORD, record.id);
        }
    }
}
