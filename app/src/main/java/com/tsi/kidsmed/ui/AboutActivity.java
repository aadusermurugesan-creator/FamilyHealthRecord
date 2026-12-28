package com.tsi.kidsmed.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import com.tsi.kidsmed.R;

/** What the app is, and what happens to the data. Every line describes something that exists. */
public class AboutActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        titles(getString(R.string.about_title), null);
        int[] paragraphs = {R.string.about_1, R.string.about_2, R.string.about_3,
                R.string.about_4, R.string.about_5, R.string.about_6};
        LinearLayout card = ui.card(content, (View.OnClickListener) null);
        for (int paragraph : paragraphs) {
            ui.body(card, getString(paragraph));
        }
        ui.secondary(content, getString(R.string.version_note));
    }
}
