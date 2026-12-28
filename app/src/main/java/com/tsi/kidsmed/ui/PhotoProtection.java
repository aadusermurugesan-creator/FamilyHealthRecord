package com.tsi.kidsmed.ui;

import android.content.Context;
import android.content.SharedPreferences;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.PhotoStore;

/** Starts the one-time encryption of photos stored by app 5.0 and older. */
final class PhotoProtection {
    private static final String DONE = "photos_protected";
    /** After a failure the same process does not try again at every screen. */
    private static boolean failed;

    private PhotoProtection() { }

    /** Call when a screen is ready and unlocked. Does nothing once all photos are protected. */
    static void startIfNeeded(BaseActivity activity) {
        if (failed || Tasks.busyMessage != null) {
            return;
        }
        final SharedPreferences prefs = activity.getSharedPreferences("app", Context.MODE_PRIVATE);
        if (prefs.getBoolean(DONE, false)) {
            return;
        }
        if (!PhotoStore.hasPlainPhotos(activity)) {
            prefs.edit().putBoolean(DONE, true).apply();
            return;
        }
        final Context words = activity;
        Tasks.runBlocking(activity, activity.getString(R.string.protecting_photos), new Tasks.Job() {
            @Override
            public void run(Context context) throws Exception {
                try {
                    PhotoStore.encryptExisting(context, new com.tsi.kidsmed.logic.PhotoMigration.Progress() {
                        @Override
                        public void done(final int finished, final int total) {
                            Tasks.MAIN.post(new Runnable() {
                                @Override
                                public void run() {
                                    Tasks.setBusy(words.getString(
                                            R.string.protecting_photos_n, finished, total));
                                }
                            });
                        }
                    });
                } catch (Exception e) {
                    failed = true;
                    throw e;
                }
                prefs.edit().putBoolean(DONE, true).commit();
            }
        }, null, activity.getString(R.string.protect_photos_failed), false);
    }
}
