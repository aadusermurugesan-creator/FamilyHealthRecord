package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.R;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.tsi.kidsmed.data.Models.Avoid;
import com.tsi.kidsmed.logic.Validator;

/** Add, edit or delete a medicine the child should avoid. */
public class AvoidFormActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        long id = extra(ID);
        final Avoid avoid = id == 0 ? new Avoid() : repo.avoid(id);
        if (avoid == null) {
            finish();
            return;
        }
        if (id == 0) {
            avoid.childId = extra(CHILD_ID);
        }
        titles(getString(R.string.avoid_title), null);
        LinearLayout form = ui.card(content, (View.OnClickListener) null);
        final EditText name = ui.field(form, getString(R.string.medicine_name_required), Ui.TEXT, avoid.name);
        final EditText reason = ui.field(form, getString(R.string.reason_field),
                Ui.MULTILINE, avoid.reason);
        ui.primary(dockBar(), getString(R.string.save), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (new FormCheck()
                        .field(name, Validator.required(Ui.value(name), R.string.medicine_name)).ok()) {
                    avoid.name = Ui.value(name);
                    avoid.reason = Ui.value(reason);
                    repo.save(avoid);
                    finish();
                }
            }
        });
        if (id != 0) {
            ui.destructive(content, getString(R.string.delete), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    confirm(getString(R.string.delete_entry_q), getString(R.string.no_longer_warn, avoid.name), getString(R.string.delete), new Runnable() {
                                @Override
                                public void run() {
                                    repo.deleteAvoid(avoid.id);
                                    finish();
                                }
                            });
                }
            });
        }
        trackChanges();
    }
}
