package com.tsi.kidsmed.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restores alarms after reboot, app update, a clock or time zone change, or a change of the
 * exact alarm permission. */
public class RescheduleReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Reminders.rescheduleAll(context);
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            // Missed medicine doses are shown by rescheduleAll, from the alarms that were armed.
            Reminders.showMissed(context);
        }
    }
}
