package com.tsi.kidsmed.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** A dose is due. Not exported. */
public class MedicineAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String date = intent.getStringExtra(MedicineReminders.EXTRA_DATE);
        String time = intent.getStringExtra(MedicineReminders.EXTRA_TIME);
        if (date != null && time != null) {
            MedicineReminders.show(context,
                    intent.getLongExtra(MedicineReminders.EXTRA_ID, 0), date, time);
            MedicineReminders.rescheduleAll(context);
        }
    }
}
