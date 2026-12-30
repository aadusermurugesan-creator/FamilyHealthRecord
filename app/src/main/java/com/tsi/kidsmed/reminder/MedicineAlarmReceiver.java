package com.tsi.kidsmed.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.data.Repo;

/** A dose is due. Not exported. */
public class MedicineAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String date = intent.getStringExtra(MedicineReminders.EXTRA_DATE);
        String time = intent.getStringExtra(MedicineReminders.EXTRA_TIME);
        if (date != null && time != null) {
            long id = intent.getLongExtra(MedicineReminders.EXTRA_ID, 0);
            boolean shown = MedicineReminders.show(context, id, date, time);
            MedicineReminders.rescheduleAll(context);
            // The notification is already up. The optional spoken line holds this broadcast open
            // only while it is being spoken.
            if (shown && VoiceAlert.isOn(context)) {
                Reminder reminder = new Repo(context).reminder(id);
                if (reminder != null) {
                    VoiceAlert.speakDue(context, reminder, goAsync());
                }
            }
        }
    }
}
