package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.R;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.tsi.kidsmed.data.Models.Purchase;
import com.tsi.kidsmed.data.Models.Visit;
import com.tsi.kidsmed.data.Repo;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.Validator;

/** A pharmacy purchase: date, note and photos of the bill or medicines. */
public class PurchaseFormActivity extends PhotoActivity {
    private Purchase purchase;
    private String dob;
    private EditText date, note;
    private LinearLayout photos;
    private Button delete;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // After recreation the record may have been saved already (when a photo was added).
        final long id = state != null ? state.getLong("record_id") : extra(ID);
        purchase = id == 0 ? new Purchase() : repo.purchase(id);
        Visit visit = purchase == null ? null
                : repo.visit(id == 0 ? extra(VISIT_ID) : purchase.visitId);
        if (visit == null) {
            finish();
            return;
        }
        if (id == 0) {
            purchase.visitId = visit.id;
            purchase.date = Dates.today();
        }
        dob = repo.child(visit.childId).dob;
        titles(getString(R.string.pharmacy_purchase), repo.child(visit.childId).name);
        LinearLayout form = ui.card(content, (View.OnClickListener) null);
        date = ui.dateField(form, getString(R.string.purchase_date_required), purchase.date);
        note = ui.field(form, getString(R.string.note), Ui.MULTILINE, purchase.note);
        ui.section(content, getString(R.string.bill_photos));
        photos = ui.column();
        content.addView(photos);
        photoButtons(content, Repo.PURCHASE, new Owner() {
            @Override
            public long id() {
                return save() ? purchase.id : 0;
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
        delete = ui.destructive(content, getString(R.string.delete_purchase), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirm(getString(R.string.delete_purchase_q), getString(R.string.photos_deleted), getString(R.string.delete),
                        new Runnable() {
                            @Override
                            public void run() {
                                repo.deletePurchase(purchase.id);
                                finish();
                            }
                        });
            }
        });
        showDelete();
        trackChanges();
    }

    /** Only a saved record can be deleted. */
    private void showDelete() {
        delete.setVisibility(purchase.id == 0 ? View.GONE : View.VISIBLE);
    }

    private boolean save() {
        boolean valid = new FormCheck()
                .field(date, Validator.pastDate(Ui.date(date), R.string.purchase_date, Dates.today(), dob))
                .ok();
        if (!valid) {
            return false;
        }
        purchase.date = Ui.date(date);
        purchase.note = Ui.value(note);
        repo.save(purchase);
        trackChanges();
        showDelete();
        return true;
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (purchase != null) {
            state.putLong("record_id", purchase.id);
        }
    }

    @Override
    void refresh() {
        if (photos != null && purchase != null) {
            showDelete();
            photos.removeAllViews();
            thumbnails(photos, Repo.PURCHASE, purchase.id);
        }
    }
}
