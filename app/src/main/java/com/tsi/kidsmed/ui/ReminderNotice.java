package com.tsi.kidsmed.ui;

import com.tsi.kidsmed.R;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;

import com.tsi.kidsmed.reminder.MedicineReminders;

/** Tells the user when medicine reminders cannot work fully, and offers the setting. */
final class ReminderNotice {
    private ReminderNotice() { }

    static void addIfNeeded(final BaseActivity activity, LinearLayout parent) {
        Ui ui = activity.ui;
        if (!Permissions.notificationsAllowed(activity)) {
            // Not an allergy: the error colour is kept for those.
            LinearLayout box = ui.banner(parent, false);
            ui.strong(box, activity.getString(R.string.notifications_off_reminders))
                    .setTextColor(activity.getResources().getColor(R.color.amber_text));
            ui.add(box, ui.pill(activity.getString(R.string.turn_on), true, open(activity,
                    "android.settings.APPLICATION_DETAILS_SETTINGS")), R.dimen.space_s,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        if (!MedicineReminders.exactAllowed(activity)) {
            LinearLayout box = ui.banner(parent, false);
            ui.strong(box, activity.getString(R.string.may_be_late));
            ui.body(box, activity.getString(R.string.allow_alarms));
            ui.secondaryButton(box, activity.getString(R.string.allow_ontime), open(activity,
                    "android.settings.REQUEST_SCHEDULE_EXACT_ALARM"));
        }
    }

    private static View.OnClickListener open(final BaseActivity activity, final String action) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    activity.startActivity(new Intent(action,
                            Uri.fromParts("package", activity.getPackageName(), null)));
                } catch (ActivityNotFoundException e) {
                    activity.toast(activity.getString(R.string.open_settings_manually));
                }
            }
        };
    }
}
