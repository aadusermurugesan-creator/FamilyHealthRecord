package com.tsi.kidsmed.ui;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;

/** The only runtime permission: notifications on Android 13+. */
final class Permissions {
    private static final String NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS";

    private Permissions() { }

    static boolean notificationsAllowed(Activity activity) {
        return Build.VERSION.SDK_INT < 33 || activity.checkSelfPermission(NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    static void requestNotifications(Activity activity) {
        if (!notificationsAllowed(activity)) {
            activity.requestPermissions(new String[] {NOTIFICATIONS}, 1);
        }
    }
}
