package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Lang;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.tsi.kidsmed.R;

/** Shown once, on first launch. There are no accounts, so there is nothing to sign in to. */
public class WelcomeActivity extends Activity {
    private static final String PREFS = "app";
    private static final String SEEN = "welcome_seen";

    static boolean seen(Context context) {
        return context.getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(SEEN, false);
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    /** An icon badge with a bold line and a smaller line under it. */
    private static void trust(Ui ui, LinearLayout parent, int icon, int title, int sub) {
        LinearLayout row = new LinearLayout(parent.getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(ui.badge(icon, 0));
        LinearLayout text = ui.column();
        text.setPadding(ui.size(R.dimen.space_m), 0, 0, 0);
        ui.strong(text, parent.getContext().getString(title));
        ui.secondary(text, parent.getContext().getString(sub));
        row.addView(text, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        ui.add(parent, row, R.dimen.space_l, LinearLayout.LayoutParams.MATCH_PARENT);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Ui ui = new Ui(this);
        LinearLayout column = ui.column();

        // Gradient header with the app name; the logo tile and the headline sit on the page.
        LinearLayout header = ui.column();
        header.setBackgroundResource(R.drawable.bg_header_welcome);
        int side = ui.size(R.dimen.screen_pad);
        header.setPadding(side, ui.size(R.dimen.space_xl), side, ui.size(R.dimen.space_l));
        TextView appName = new TextView(this, null, 0, R.style.Text_HeaderTitle);
        appName.setText(R.string.app_name);
        header.addView(appName);
        TextView tagline = new TextView(this, null, 0, R.style.Text_HeaderLine);
        tagline.setText(R.string.tagline);
        header.addView(tagline);
        column.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout body = ui.column();
        body.setPadding(side, ui.size(R.dimen.space_l), side, ui.size(R.dimen.space_l));
        ImageView art = new ImageView(this);
        art.setImageResource(R.drawable.art_welcome_logo);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int size = ui.size(R.dimen.art) / 2;
        LinearLayout.LayoutParams artParams = new LinearLayout.LayoutParams(size, size);
        artParams.gravity = Gravity.CENTER_HORIZONTAL;
        body.addView(art, artParams);
        TextView headline = new TextView(this, null, 0, R.style.Text_Title);
        headline.setText(R.string.welcome_headline);
        headline.setGravity(Gravity.CENTER);
        ui.add(body, headline, R.dimen.space_m);
        ui.body(body, getString(R.string.welcome_subline));
        // Three trust points; each states only what the app really does.
        trust(ui, body, R.drawable.ic_shield, R.string.trust_1_t, R.string.trust_1_s);
        trust(ui, body, R.drawable.ic_shield, R.string.trust_2_t, R.string.trust_2_s);
        trust(ui, body, R.drawable.ic_backup, R.string.trust_3_t, R.string.trust_3_s);
        ui.primary(body, getString(R.string.get_started), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(SEEN, true).apply();
                startActivity(new Intent(WelcomeActivity.this, MainActivity.class));
                finish();
            }
        });
        ui.secondaryButton(body, getString(R.string.restore_my_backup), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(WelcomeActivity.this, BackupActivity.class)
                        .putExtra(BackupActivity.FROM_WELCOME, true));
            }
        });
        column.addView(body);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(column);
        setContentView(scroll);
        Insets.apply(scroll);
    }
}
