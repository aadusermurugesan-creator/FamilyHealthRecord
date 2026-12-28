package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Lang;
import android.content.Context;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.security.AppLock;
import com.tsi.kidsmed.security.Fingerprint;

/**
 * Asks for the PIN or a fingerprint. It reads no records. The only way out without unlocking is
 * back to the phone's home screen, or to the one emergency card the user chose to show.
 */
public class LockActivity extends Activity {
    private Ui ui;
    private LinearLayout column;
    private TextView message;
    private LinearLayout dots;
    private final StringBuilder pin = new StringBuilder();
    private boolean checking;
    private boolean recovering;
    private CancellationSignal fingerprint;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            String wait = PinCheck.waitText(LockActivity.this);
            if (!wait.isEmpty()) {
                message.setText(wait);
                Tasks.MAIN.postDelayed(this, 1000);
            } else {
                message.setText(getString(R.string.records_locked));
            }
        }
    };

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        AppLock.applySecureFlag(this);
        ui = new Ui(this);
        column = ui.column();
        column.setGravity(Gravity.CENTER);
        int pad = ui.size(R.dimen.space_xl);
        column.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundResource(R.color.background);
        scroll.addView(column);
        // Gradient header with the app name above the PIN pad.
        LinearLayout root = ui.column();
        LinearLayout header = ui.column();
        header.setBackgroundResource(R.drawable.bg_header_welcome);
        header.setPadding(pad, pad, pad, ui.size(R.dimen.space_l));
        TextView appName = new TextView(this, null, 0, R.style.Text_HeaderTitle);
        appName.setText(R.string.app_name);
        header.addView(appName);
        root.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        Insets.apply(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!AppLock.isLocked(this)) {
            finish();
            return;
        }
        if (recovering) {
            return;
        }
        showPinPad();
        if (AppLock.fingerprintWanted(this) && Fingerprint.available(this)) {
            listen();
        }
    }

    @Override
    protected void onPause() {
        stopListening();
        Tasks.MAIN.removeCallbacks(tick);
        super.onPause();
    }

    /** A text link that shares the row equally; at least 48dp high. */
    private void link(LinearLayout row, String label, View.OnClickListener onClick) {
        android.widget.Button link = new android.widget.Button(this, null, 0, R.style.Button_Text);
        link.setText(label);
        link.setOnClickListener(onClick);
        row.addView(link, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
    }

    private void showPinPad() {
        recovering = false;
        pin.setLength(0);
        column.removeAllViews();
        TextView title = ui.title(column, getString(R.string.enter_pin));
        title.setGravity(Gravity.CENTER);
        message = ui.secondary(column, "");
        message.setGravity(Gravity.CENTER);
        message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER);
        dots.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        ui.add(column, dots, R.dimen.space_l);
        showDots();
        keyRow("1", "2", "3");
        keyRow("4", "5", "6");
        keyRow("7", "8", "9");
        keyRow("", "0", getString(R.string.key_delete));
        // One row of links: fingerprint, emergency card, forgot PIN (each only when it applies).
        LinearLayout links = new LinearLayout(this);
        links.setGravity(Gravity.CENTER);
        if (AppLock.fingerprintWanted(this) && Fingerprint.available(this)) {
            link(links, getString(R.string.use_fingerprint), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    listen();
                }
            });
        }
        final long emergency = AppLock.emergencyChild(this);
        if (emergency != 0) {
            link(links, getString(R.string.emergency_card), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(LockActivity.this, EmergencyLockActivity.class));
                }
            });
        }
        link(links, getString(R.string.forgot_pin_q), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRecovery();
            }
        });
        ui.add(column, links, R.dimen.space_m, LinearLayout.LayoutParams.MATCH_PARENT);
        tick.run();
    }

    private void keyRow(String... keys) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        int size = ui.size(R.dimen.key);
        for (final String key : keys) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.leftMargin = params.rightMargin = ui.size(R.dimen.space_s);
            if (key.isEmpty()) {
                row.addView(new View(this), params);
                continue;
            }
            boolean digit = key.matches("[0-9]");
            Button button = new Button(this, null, 0, R.style.Button_Text);
            button.setText(key);
            button.setPadding(0, 0, 0, 0);
            if (digit) {
                button.setBackgroundResource(R.drawable.bg_key);
                button.setTextColor(getResources().getColor(R.color.text));
                button.setTextSize(TypedValue.COMPLEX_UNIT_PX, ui.size(R.dimen.text_key));
            } else {
                button.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                        ui.size(R.dimen.text_caption));
                button.setContentDescription(getString(R.string.delete_digit));
            }
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    press(key);
                }
            });
            row.addView(button, params);
        }
        ui.add(column, row, R.dimen.space_m);
    }

    private void press(String key) {
        if (checking || AppLock.waitMillis(this) > 0) {
            return;
        }
        if (!key.matches("[0-9]")) {
            if (pin.length() > 0) {
                pin.setLength(pin.length() - 1);
            }
        } else if (pin.length() < AppLock.pinLength(this)) {
            pin.append(key);
        }
        showDots();
        if (pin.length() == AppLock.pinLength(this)) {
            check();
        }
    }

    private void showDots() {
        int length = AppLock.pinLength(this);
        dots.removeAllViews();
        int size = ui.size(R.dimen.pin_dot);
        for (int i = 0; i < length; i++) {
            View dot = new View(this);
            dot.setBackgroundResource(
                    i < pin.length() ? R.drawable.bg_dot_on : R.drawable.bg_dot_off);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.leftMargin = params.rightMargin = ui.size(R.dimen.space_s);
            dots.addView(dot, params);
        }
        dots.setContentDescription(getString(R.string.digits_entered, pin.length(), length));
    }

    private void check() {
        checking = true;
        message.setText(getString(R.string.checking));
        boolean started = PinCheck.run(this, pin.toString(), false, new PinCheck.Outcome() {
            @Override
            public void done(boolean correct) {
                checking = false;
                if (correct) {
                    finish();
                    return;
                }
                pin.setLength(0);
                showDots();
                if (PinCheck.waitText(LockActivity.this).isEmpty()) {
                    message.setText(getString(R.string.wrong_pin_retry));
                } else {
                    tick.run();
                }
            }
        });
        if (!started) {
            checking = false;
            tick.run();
        }
    }

    private void listen() {
        stopListening();
        if (message != null && AppLock.waitMillis(this) == 0) {
            message.setText(getString(R.string.touch_sensor));
        }
        fingerprint = Fingerprint.listen(this, new Fingerprint.Result() {
            @Override
            public void unlocked() {
                AppLock.unlock(LockActivity.this);
                finish();
            }

            @Override
            public void message(String text) {
                if (message != null) {
                    message.setText(text);
                }
            }
        });
    }

    private void stopListening() {
        if (fingerprint != null) {
            fingerprint.cancel();
            fingerprint = null;
        }
    }

    /** A forgotten PIN is replaced with the recovery code written down at setup. */
    private void showRecovery() {
        stopListening();
        Tasks.MAIN.removeCallbacks(tick);
        recovering = true;
        column.removeAllViews();
        ui.title(column, getString(R.string.forgot_pin));
        ui.body(column, getString(R.string.enter_recovery));
        final EditText code = ui.field(column, getString(R.string.recovery_code), InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, "");
        ui.primary(column, getString(R.string.set_new_pin), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                recover(code);
            }
        });
        ui.textButton(column, getString(R.string.back), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPinPad();
            }
        });
    }

    private void recover(final EditText code) {
        if (checking) {
            return;
        }
        checking = true;
        boolean started = PinCheck.run(this, Ui.value(code), true, new PinCheck.Outcome() {
            @Override
            public void done(boolean correct) {
                checking = false;
                if (correct) {
                    startActivity(new Intent(LockActivity.this, AppLockActivity.class)
                            .putExtra(AppLockActivity.RESET, true));
                    finish();
                } else {
                    Ui.showError(code, getString(R.string.code_incorrect, PinCheck.waitText(LockActivity.this)));
                }
            }
        });
        if (!started) {
            checking = false;
            Ui.showError(code, PinCheck.waitText(this));
        }
    }

    @Override
    public void onBackPressed() {
        if (recovering) {
            showPinPad();
        } else {
            moveTaskToBack(true);
        }
    }
}
