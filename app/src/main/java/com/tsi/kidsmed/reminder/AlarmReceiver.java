package com.tsi.kidsmed.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fired by AlarmManager. Not exported. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String due = intent.getStringExtra(Reminders.EXTRA_DUE);
        if (due != null) {
            Reminders.show(context, intent.getLongExtra(Reminders.EXTRA_ID, 0), due,
                    intent.getIntExtra(Reminders.EXTRA_KIND, 0));
        }
    }
}
