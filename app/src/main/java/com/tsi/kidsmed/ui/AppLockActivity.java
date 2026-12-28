package com.tsi.kidsmed.ui;

import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.logic.LockPolicy;
import com.tsi.kidsmed.logic.Secrets;
import com.tsi.kidsmed.security.AppLock;
import com.tsi.kidsmed.security.Fingerprint;

/** Turns app lock on or off, or changes the PIN. */
public class AppLockActivity extends BaseActivity {
    /** Set after the recovery code was accepted: the old PIN is not asked for. */
    static final String RESET = "reset";
    private static final int PIN = InputType.TYPE_CLASS_NUMBER
            | InputType.TYPE_NUMBER_VARIATION_PASSWORD;

    private boolean needsCurrent;
    private boolean busy;
    private EditText current, first, repeat;
    private CheckBox fingerprint;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        titles(getString(R.string.app_lock), null);
        needsCurrent = AppLock.isEnabled(this) && !getIntent().getBooleanExtra(RESET, false);
        LinearLayout intro = ui.card(content, (View.OnClickListener) null);
        ui.body(intro, getString(R.string.lock_intro));
        ui.secondary(intro, getString(R.string.lock_limit));
        LinearLayout form = ui.card(content, (View.OnClickListener) null);
        if (needsCurrent) {
            current = ui.field(form, getString(R.string.current_pin), PIN, "");
        }
        first = ui.field(form, getString(R.string.new_pin), PIN, "");
        repeat = ui.field(form, getString(R.string.repeat_pin), PIN, "");
        if (Fingerprint.available(this)) {
            fingerprint = ui.checkBox(form, getString(R.string.also_fingerprint),
                    AppLock.fingerprintWanted(this));
            ui.secondary(form, getString(R.string.any_fingerprint));
        }
        ui.primary(content, AppLock.isEnabled(this) ? getString(R.string.change_pin) : getString(R.string.turn_on_lock),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        next();
                    }
                });
        if (needsCurrent) {
            ui.destructive(content, getString(R.string.turn_off_lock), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    withCurrentPin(new Runnable() {
                        @Override
                        public void run() {
                            AppLock.disable(AppLockActivity.this);
                            AppLock.setEmergencyChild(AppLockActivity.this, 0);
                            toast(getString(R.string.lock_off));
                            finish();
                        }
                    });
                }
            });
        }
    }

    private void next() {
        String pin = Ui.value(first);
        boolean valid = new FormCheck()
                .field(first, LockPolicy.isPin(pin) ? null : getString(R.string.use_4_6))
                .field(repeat, pin.equals(Ui.value(repeat)) ? null : getString(R.string.pins_differ))
                .ok();
        if (!valid) {
            return;
        }
        final boolean useFingerprint = fingerprint != null && fingerprint.isChecked();
        Runnable show = new Runnable() {
            @Override
            public void run() {
                // The validated value: the field may be edited while the current PIN is checked.
                showCode(pin, useFingerprint);
            }
        };
        if (needsCurrent) {
            withCurrentPin(show);
        } else {
            show.run();
        }
    }

    private void withCurrentPin(final Runnable then) {
        if (busy) {
            return;
        }
        busy = true;
        boolean started = PinCheck.run(this, Ui.value(current), false, new PinCheck.Outcome() {
            @Override
            public void done(boolean correct) {
                busy = false;
                if (correct) {
                    then.run();
                } else {
                    Ui.showError(current, getString(R.string.wrong_pin, PinCheck.waitText(AppLockActivity.this)));
                }
            }
        });
        if (!started) {
            busy = false;
            Ui.showError(current, PinCheck.waitText(this));
        }
    }

    /** The lock is switched on only after the user confirms having noted the code. */
    private void showCode(final String pin, final boolean useFingerprint) {
        final String code = Secrets.recoveryCode();
        content.removeAllViews();
        LinearLayout card = ui.card(content, R.drawable.bg_card_emergency);
        ui.title(card, getString(R.string.write_down_code));
        TextView shown = ui.title(card, code);
        shown.setGravity(Gravity.CENTER);
        shown.setTextSize(TypedValue.COMPLEX_UNIT_PX, ui.size(R.dimen.text_hero));
        ui.body(card, getString(R.string.code_only_way));
        ui.body(card, getString(R.string.without_both));
        ui.primary(content, getString(R.string.written_down), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppLock.set(AppLockActivity.this, pin, code, useFingerprint);
                toast(getString(R.string.lock_on));
                finish();
            }
        });
        ui.textButton(content, getString(R.string.cancel), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        // The code must not appear in screenshots, even before the lock is on.
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    }
}
