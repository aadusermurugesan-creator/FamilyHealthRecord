package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.Texts;
import com.tsi.kidsmed.R;
import android.app.Activity;
import android.content.Context;

import com.tsi.kidsmed.security.AppLock;

/** Checks a PIN or recovery code off the main thread, honouring the wait after wrong tries. */
final class PinCheck {
    interface Outcome {
        void done(boolean correct);
    }

    private PinCheck() { }

    /** Returns false, without checking, while a wait is running. */
    static boolean run(final Activity activity, final String secret, final boolean recovery,
            final Outcome outcome) {
        if (!AppLock.beginTry(activity)) {
            return false;
        }
        final Context context = activity.getApplicationContext();
        new Thread() {
            @Override
            public void run() {
                final boolean correct = recovery ? AppLock.checkRecovery(context, secret)
                        : AppLock.checkPin(context, secret);
                Tasks.MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (correct) {
                            AppLock.unlock(context);
                        }
                        if (!activity.isFinishing() && !activity.isDestroyed()) {
                            outcome.done(correct);
                        }
                    }
                });
            }
        }.start();
        return true;
    }

    static String waitText(Context context) {
        long seconds = (AppLock.waitMillis(context) + 999) / 1000;
        if (seconds <= 0) {
            return "";
        }
        return seconds >= 120
                ? Texts.plural(context, R.plurals.wait_minutes, (int) ((seconds + 59) / 60))
                : Texts.plural(context, R.plurals.wait_seconds, (int) seconds);
    }
}
