package com.tsi.kidsmed.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.tsi.kidsmed.data.AutoBackup;

/** The "Taken" button of a medicine notification. Not exported. */
public class MedicineActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String date = intent.getStringExtra(MedicineReminders.EXTRA_DATE);
        String time = intent.getStringExtra(MedicineReminders.EXTRA_TIME);
        if (date != null && time != null) {
            MedicineReminders.markTaken(context,
                    intent.getLongExtra(MedicineReminders.EXTRA_ID, 0), date, time);
            AutoBackup.scheduleIfNeeded(context);
        }
    }
}
