package com.tsi.kidsmed.reminder;

import com.tsi.kidsmed.Lang;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Reminder;
import com.tsi.kidsmed.data.Repo;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.MedicinePlanner;
import com.tsi.kidsmed.ui.ReminderListActivity;

import java.util.HashSet;
import java.util.Set;
import java.util.TimeZone;

/**
 * Medicine reminders: one alarm per reminder time, for its next occurrence. Each delivery arms
 * the following one.
 */
public final class MedicineReminders {
    private static final String PREFS = "medicine_reminders";
    private static final String SCHEDULED = "scheduled";
    private static final String SHOWN = "shown";
    private static final String CHANNEL = "medicines";
    private static final String TAG = "medicine/";
    static final String EXTRA_ID = "reminder_id";
    static final String EXTRA_DATE = "date";
    static final String EXTRA_TIME = "time";

    private MedicineReminders() { }

    /** Exact alarms need the user's permission on Android 12 and later. */
    public static boolean exactAllowed(Context context) {
        if (Build.VERSION.SDK_INT < 31) {
            return true;
        }
        try {
            Object alarms = context.getSystemService(Context.ALARM_SERVICE);
            return (Boolean) AlarmManager.class.getMethod("canScheduleExactAlarms")
                    .invoke(alarms);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    public static synchronized void rescheduleAll(Context context) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        SharedPreferences prefs = prefs(context);
        Set<String> previous = set(prefs, SCHEDULED);
        for (String key : previous) {
            String[] parts = key.split("\\|");
            PendingIntent old = alarmIntent(context, Long.parseLong(parts[0]), parts[1], parts[2]);
            alarms.cancel(old);
            old.cancel();
        }
        long now = System.currentTimeMillis();
        TimeZone zone = TimeZone.getDefault();
        boolean exact = exactAllowed(context);
        Set<String> scheduled = new HashSet<String>();
        for (Reminder r : new Repo(context).reminders()) {
            // A paused reminder gets no alarm (also after a reboot, which comes through here).
            for (String[] plan : MedicinePlanner.planned(
                    r.paused, r.start, r.end, r.times, now, zone)) {
                arm(alarms, exact, MedicinePlanner.triggerAt(plan[0], plan[1], zone),
                        alarmIntent(context, r.id, plan[0], plan[1]));
                scheduled.add(MedicinePlanner.key(r.id, plan[0], plan[1]));
            }
        }
        prefs.edit().putStringSet(SCHEDULED, scheduled).commit();
        // An alarm that was late has just been cancelled above: show it now instead.
        for (String key : previous) {
            String[] parts = key.split("\\|");
            String missed = scheduled.contains(key) ? null
                    : MedicinePlanner.missedDate(parts[1], parts[2], now, zone);
            if (missed != null) {
                show(context, Long.parseLong(parts[0]), missed, parts[2]);
            }
        }
    }

    private static void arm(AlarmManager alarms, boolean exact, long at, PendingIntent intent) {
        if (exact) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent);
                return;
            } catch (SecurityException e) {
                // The permission was withdrawn meanwhile: fall back to an inexact alarm.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent);
    }

    /**
     * Shows one dose once, unless it was taken or the reminder changed meanwhile. Returns
     * whether a notification was posted.
     */
    static synchronized boolean show(Context context, long id, String date, String time) {
        Repo repo = new Repo(context);
        Reminder r = repo.reminder(id);
        SharedPreferences prefs = prefs(context);
        Set<String> shown = set(prefs, SHOWN);
        String key = MedicinePlanner.key(id, date, time);
        if (r == null || !MedicinePlanner.shows(r.paused, r.start, r.end, date)
                || !MedicinePlanner.times(r.times).contains(time)
                || shown.contains(key) || repo.isTaken(id, date, time)) {
            return false;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        String text = r.childName + ": " + r.medicine
                + (r.dose.isEmpty() ? "" : ", " + r.dose)
                + (r.food.isEmpty() ? "" : ", " + r.food);
        Intent open = new Intent(context, ReminderListActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(Reminders.FROM_NOTIFICATION, true);
        Context words = Lang.wrap(context);
        String title = words.getString(R.string.n_medicine_title, com.tsi.kidsmed.Texts.time(words, time));
        String channel = words.getString(R.string.medicine_reminders);
        Notification.Builder builder = new Notification.Builder(context)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(PendingIntent.getActivity(context, 1, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true)
                .setDefaults(Notification.DEFAULT_ALL)
                .setPriority(Notification.PRIORITY_HIGH)
                // No name or medicine on a locked phone.
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(Notifications.generic(context,
                        words.getString(R.string.medicine_reminder), CHANNEL, channel, 4));
        builder.addAction(takenAction(context, id, date, time));
        Notifications.applyChannel(manager, builder, CHANNEL, channel, 4);
        manager.notify(tag(id, time), 1, builder.build());
        // Keep only recent entries so that the list does not grow.
        String oldest = Dates.addDays(Dates.today(), -2);
        Set<String> kept = new HashSet<String>();
        for (String entry : shown) {
            if (entry.split("\\|")[1].compareTo(oldest) >= 0) {
                kept.add(entry);
            }
        }
        kept.add(key);
        prefs.edit().putStringSet(SHOWN, kept).commit();
        return true;
    }

    private static Notification.Action takenAction(Context context, long id, String date,
            String time) {
        Intent taken = new Intent(context, MedicineActionReceiver.class)
                .setData(Uri.parse("kidsmed://taken/" + id + "/" + date + "/" + time))
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_DATE, date)
                .putExtra(EXTRA_TIME, time);
        Notification.Action.Builder action = new Notification.Action.Builder(
                R.drawable.ic_notification, Lang.wrap(context).getString(R.string.taken),
                PendingIntent.getBroadcast(context, 0, taken,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                // A locked phone must be unlocked before "Taken" is recorded.
                Notification.Action.Builder.class
                        .getMethod("setAuthenticationRequired", boolean.class)
                        .invoke(action, true);
            } catch (ReflectiveOperationException ignored) {
                // The action still works without it.
            }
        }
        return action.build();
    }

    /** Records a dose and removes its notification. */
    public static void markTaken(Context context, long id, String date, String time) {
        new Repo(context).setTaken(id, date, time, true);
        dismiss(context, id, time);
    }

    public static void dismiss(Context context, long id, String time) {
        ((NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE))
                .cancel(tag(id, time), 1);
    }

    /** Call before deleting or changing a reminder. */
    public static void dismissAll(Context context, Reminder r) {
        for (String time : MedicinePlanner.times(r.times)) {
            dismiss(context, r.id, time);
        }
    }

    /**
     * After the name or dose of a reminder changed: a dose notification that is on screen is
     * posted again with the new text, in place of the old one (same tag and number), instead of
     * disappearing. Nothing changes for doses that are not showing or were taken.
     */
    public static synchronized void refreshShown(Context context, Reminder r) {
        try {
            NotificationManager manager = (NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            android.service.notification.StatusBarNotification[] active =
                    manager.getActiveNotifications();
            SharedPreferences prefs = prefs(context);
            for (String time : MedicinePlanner.times(r.times)) {
                boolean showing = false;
                for (android.service.notification.StatusBarNotification note : active) {
                    showing |= note.getId() == 1 && tag(r.id, time).equals(note.getTag());
                }
                if (!showing) {
                    continue;
                }
                // The newest dose of this reminder time that was shown.
                String latest = null;
                Set<String> shown = set(prefs, SHOWN);
                for (String entry : shown) {
                    String[] parts = entry.split("\\|");
                    if (parts.length == 3 && parts[0].equals(String.valueOf(r.id))
                            && parts[2].equals(time)
                            && (latest == null || parts[1].compareTo(latest) > 0)) {
                        latest = parts[1];
                    }
                }
                if (latest != null) {
                    shown.remove(MedicinePlanner.key(r.id, latest, time));
                    prefs.edit().putStringSet(SHOWN, shown).commit();
                    show(context, r.id, latest, time);
                }
            }
        } catch (RuntimeException e) {
            // Some phones refuse to list notifications: the old text must still not stay.
            dismissAll(context, r);
        }
    }

    /** Call before deleting a prescribed medicine: its reminders are deleted with it. */
    public static void dismissForMedicine(Context context, long medicineId) {
        for (Reminder r : new Repo(context).reminders()) {
            if (r.medicineId == medicineId) {
                dismissAll(context, r);
            }
        }
    }

    /** After a restore the ids may belong to different reminders. */
    public static void forgetShown(Context context) {
        prefs(context).edit().remove(SHOWN).commit();
    }

    private static String tag(long id, String time) {
        return TAG + id + "/" + time;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static Set<String> set(SharedPreferences prefs, String name) {
        return new HashSet<String>(prefs.getStringSet(name, new HashSet<String>()));
    }

    /** The data URI makes each reminder time a distinct alarm. */
    private static PendingIntent alarmIntent(Context context, long id, String date, String time) {
        Intent intent = new Intent(context, MedicineAlarmReceiver.class)
                .setData(Uri.parse("kidsmed://dose/" + id + "/" + time))
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_DATE, date)
                .putExtra(EXTRA_TIME, time);
        return PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
