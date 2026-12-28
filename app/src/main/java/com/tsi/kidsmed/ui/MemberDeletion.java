package com.tsi.kidsmed.ui;

import android.app.NotificationManager;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Child;
import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.data.Models.Vaccination;
import com.tsi.kidsmed.reminder.MedicineReminders;
import com.tsi.kidsmed.reminder.Reminders;
import com.tsi.kidsmed.security.AppLock;

/** Deletes a family member after confirmation, with all their records and notifications. */
final class MemberDeletion {
    private MemberDeletion() { }

    /** Asks first; after the member is gone, {@code after} runs on the screen's thread. */
    static void confirmAndDelete(final BaseActivity screen, final Child child,
            final Runnable after) {
        screen.confirm(screen.getString(R.string.delete_name_q, child.name),
                screen.getString(R.string.delete_member_text),
                screen.getString(R.string.delete), new Runnable() {
                    @Override
                    public void run() {
                        NotificationManager notifications = (NotificationManager)
                                screen.getSystemService(BaseActivity.NOTIFICATION_SERVICE);
                        for (Vaccination v : screen.repo.vaccinations(child.id)) {
                            notifications.cancel((int) v.id);
                        }
                        for (Reminder r : screen.repo.reminders()) {
                            if (r.childId == child.id) {
                                MedicineReminders.dismissAll(screen, r);
                            }
                        }
                        if (AppLock.emergencyChild(screen) == child.id) {
                            AppLock.setEmergencyChild(screen, 0);
                        }
                        screen.repo.deleteChild(child.id);
                        Reminders.rescheduleAll(screen);
                        after.run();
                    }
                });
    }
}
