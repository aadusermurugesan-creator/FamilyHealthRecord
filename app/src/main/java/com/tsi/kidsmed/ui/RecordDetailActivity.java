package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.R;
import android.view.View;
import android.widget.LinearLayout;

import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Medicine;
import com.tsi.kidsmed.data.Models.Record;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.data.Repo;
import com.tsi.kidsmed.logic.Dates;

/** Everything recorded about one uploaded document. */
public class RecordDetailActivity extends PhotoActivity {
    @Override
    void refresh() {
        final Record record = repo.record(extra(ID));
        Child child = record == null ? null : repo.child(record.childId);
        if (child == null) {
            finish();
            return;
        }
        titles(Texts.value(this, record.type), child.name);
        content.removeAllViews();
        LinearLayout card = ui.card(content, (View.OnClickListener) null);
        ui.headline(card, Texts.recordTitle(this, record.title, record.type),
                getString(R.string.options_for, Texts.recordTitle(this, record.title, record.type)),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        editDeleteSheet(Texts.recordTitle(RecordDetailActivity.this,
                                record.title, record.type),
                                intent(RecordFormActivity.class, ID, record.id));
                    }
                });
        ui.detail(card, getString(R.string.family_member), child.name);
        ui.detail(card, getString(R.string.date), Dates.display(record.date));
        ui.detail(card, getString(R.string.description), record.description);
        ui.section(content, getString(R.string.files));
        thumbnails(content, Repo.RECORD, record.id);

        final Visit visit = record.visitId == 0 ? null : repo.visit(record.visitId);
        if (visit != null) {
            ui.section(content, getString(R.string.linked_visit));
            LinearLayout linked = ui.card(content, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(intent(VisitActivity.class, VISIT_ID, visit.id));
                }
            });
            ui.strong(linked, visit.hospital);
            ui.detail(linked, getString(R.string.visit_date), Dates.display(visit.date));
            ui.detail(linked, getString(R.string.doctor), visit.doctor);
            ui.detail(linked, getString(R.string.symptoms), visit.symptoms);
            ui.detail(linked, getString(R.string.treatment), visit.treatment);
            for (Medicine m : repo.medicines(visit.id)) {
                ui.detail(linked, getString(R.string.medicine_line, m.name),
                        MedicineFormActivity.summary(this, m));
            }
        }
    }
}
