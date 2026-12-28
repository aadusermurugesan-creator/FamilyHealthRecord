package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Lang;
import android.content.Context;
import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Repo;
import com.tsi.kidsmed.security.AppLock;

/**
 * The one card the user chose to show without the PIN. It offers calling and going back to the
 * lock screen, and no way into the rest of the app.
 */
public class EmergencyLockActivity extends Activity {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        AppLock.applySecureFlag(this);
        setTitle(getString(R.string.emergency_card));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The choice is read from settings only; an intent cannot pick another member.
        long id = AppLock.emergencyChild(this);
        Repo repo = new Repo(this);
        Child child = id == 0 ? null : repo.child(id);
        if (child == null) {
            finish();
            return;
        }
        Ui ui = new Ui(this);
        LinearLayout column = ui.column();
        int pad = ui.size(R.dimen.space_l);
        column.setPadding(pad, ui.size(R.dimen.space_xs), pad, ui.size(R.dimen.space_bottom));
        new EmergencyCardView(repo, child).render(this, ui, column);
        ui.textButton(column, getString(R.string.back_to_lock), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        ScrollView scroll = new ScrollView(this);
        scroll.addView(column);
        setContentView(scroll);
        Insets.apply(scroll);
    }
}
