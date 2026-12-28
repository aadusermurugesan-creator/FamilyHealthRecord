package com.tsi.kidsmed.security;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.WindowManager;

import com.tsi.kidsmed.logic.LockPolicy;
import com.tsi.kidsmed.logic.LockSession;
import com.tsi.kidsmed.logic.Secrets;

/**
 * App lock settings and state. Only salted PBKDF2 hashes of the PIN and recovery code are stored.
 * The lock guards the screens; it does not encrypt the database. These settings are not part of
 * backups.
 */
public final class AppLock {
    private static final String PREFS = "lock";
    private static final int ITERATIONS = 60000;
    private static final int HASH_BYTES = 32;

    private static final LockSession SESSION = new LockSession();

    private AppLock() { }

    /** Watches the screens of the app to know when it leaves and returns. */
    public static void watch(Application application, final Runnable onBackground) {
        application.registerActivityLifecycleCallbacks(
                new Application.ActivityLifecycleCallbacks() {
                    private int started;

                    @Override
                    public void onActivityStarted(Activity activity) {
                        started++;
                    }

                    @Override
                    public void onActivityStopped(Activity activity) {
                        // A rotation stops and restarts the screen; that is not leaving.
                        if (--started == 0 && !activity.isChangingConfigurations()) {
                            SESSION.background();
                            onBackground.run();
                        }
                    }

                    @Override
                    public void onActivityResumed(Activity activity) { }

                    @Override
                    public void onActivityCreated(Activity activity, Bundle state) { }

                    @Override
                    public void onActivityPaused(Activity activity) { }

                    @Override
                    public void onActivitySaveInstanceState(Activity activity, Bundle state) { }

                    @Override
                    public void onActivityDestroyed(Activity activity) { }
                });
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isEnabled(Context context) {
        return prefs(context).contains("pin_hash");
    }

    public static boolean isLocked(Context context) {
        return isEnabled(context) && !SESSION.isUnlocked();
    }

    public static void unlock(Context context) {
        SESSION.unlock();
        prefs(context).edit().remove("failures").remove("wait_start").commit();
    }

    /** Blocks screenshots and the recent-apps preview while the lock is on. */
    public static void applySecureFlag(Activity activity) {
        if (isEnabled(activity)) {
            activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    /** Turns the lock on, or replaces the PIN and recovery code. Slow: hashes twice. */
    public static void set(Context context, String pin, String recoveryCode,
            boolean fingerprint) {
        SharedPreferences.Editor edit = prefs(context).edit();
        store(edit, "pin", pin);
        store(edit, "recovery", Secrets.normalizeCode(recoveryCode));
        edit.putInt("pin_length", pin.length()).putBoolean("fingerprint", fingerprint)
                .remove("failures").remove("wait_start").commit();
        SESSION.unlock();
    }

    public static void disable(Context context) {
        prefs(context).edit().clear().commit();
    }

    private static void store(SharedPreferences.Editor edit, String name, String secret) {
        byte[] salt = Secrets.random(Secrets.SALT_BYTES);
        edit.putString(name + "_salt", Secrets.hex(salt));
        edit.putString(name + "_hash", Secrets.hex(
                Secrets.pbkdf2(secret.toCharArray(), salt, ITERATIONS, HASH_BYTES)));
    }

    /**
     * Counts a try before it is checked, so that closing the app during the check does not give a
     * free guess. Returns false while a wait is running. Main thread.
     */
    public static boolean beginTry(Context context) {
        if (waitMillis(context) > 0) {
            return false;
        }
        SharedPreferences prefs = prefs(context);
        prefs.edit().putInt("failures", prefs.getInt("failures", 0) + 1)
                .putLong("wait_start", SystemClock.elapsedRealtime()).commit();
        return true;
    }

    public static long waitMillis(Context context) {
        SharedPreferences prefs = prefs(context);
        long now = SystemClock.elapsedRealtime();
        long stored = prefs.getLong("wait_start", 0);
        long start = LockPolicy.waitStart(stored, now);
        if (start != stored) {
            prefs.edit().putLong("wait_start", start).commit();
        }
        return LockPolicy.remainingMillis(prefs.getInt("failures", 0), start, now);
    }

    /** Slow: run off the main thread. */
    public static boolean checkPin(Context context, String pin) {
        return check(context, "pin", pin);
    }

    /** Slow: run off the main thread. */
    public static boolean checkRecovery(Context context, String code) {
        return check(context, "recovery", Secrets.normalizeCode(code));
    }

    private static boolean check(Context context, String name, String secret) {
        SharedPreferences prefs = prefs(context);
        String salt = prefs.getString(name + "_salt", "");
        String hash = prefs.getString(name + "_hash", "");
        if (secret.isEmpty() || hash.isEmpty()) {
            return false;
        }
        return Secrets.matches(Secrets.unhex(hash), Secrets.pbkdf2(
                secret.toCharArray(), Secrets.unhex(salt), ITERATIONS, HASH_BYTES));
    }

    public static int pinLength(Context context) {
        return prefs(context).getInt("pin_length", LockPolicy.MIN_PIN);
    }

    public static boolean fingerprintWanted(Context context) {
        return prefs(context).getBoolean("fingerprint", false);
    }

    /** The one member whose emergency card opens from the lock screen; 0 means none. */
    public static long emergencyChild(Context context) {
        return context.getSharedPreferences("app", Context.MODE_PRIVATE)
                .getLong("emergency_child", 0);
    }

    public static void setEmergencyChild(Context context, long childId) {
        context.getSharedPreferences("app", Context.MODE_PRIVATE).edit()
                .putLong("emergency_child", childId).commit();
    }
}
