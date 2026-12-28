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

import com.tsi.kidsmed.R;
import com.tsi.kidsmed.data.Models.Vaccination;
import com.tsi.kidsmed.data.Repo;
import com.tsi.kidsmed.logic.Dates;
import com.tsi.kidsmed.logic.ReminderPlanner;
import com.tsi.kidsmed.logic.VaccineSchedule;
import com.tsi.kidsmed.ui.VaccinationListActivity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;

/** Schedules, cancels and shows vaccination reminders; also re-arms medicine reminders. */
public final class Reminders {
    private static final String PREFS = "reminders";
    private static final String SCHEDULED = "scheduled";
    private static final String CHANNEL = "vaccines";
    /** Set on the intent of a tapped notification. */
    public static final String FROM_NOTIFICATION = "from_notification";
    static final String EXTRA_ID = "vaccination_id";
    static final String EXTRA_DUE = "due";
    static final String EXTRA_KIND = "kind";

    private Reminders() { }

    /**
     * Cancels every alarm set earlier and schedules the currently pending ones. Call after any
     * change to vaccinations or children; this covers edit, delete, restore and reboot.
     */
    public static synchronized void rescheduleAll(Context context) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> previous = new HashSet<String>(
                prefs.getStringSet(SCHEDULED, new HashSet<String>()));
        for (String key : previous) {
            String[] parts = key.split(":");
            PendingIntent old = alarmIntent(context, Long.parseLong(parts[0]),
                    Integer.parseInt(parts[1]), "");
            alarms.cancel(old);
            old.cancel();
        }
        Set<String> scheduled = new HashSet<String>();
        long now = System.currentTimeMillis();
        for (Vaccination v : pending(context)) {
            for (ReminderPlanner.Reminder r
                    : ReminderPlanner.upcoming(v.nextDue, now, TimeZone.getDefault())) {
                // Inexact-while-idle needs no exact alarm permission.
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.atMillis,
                        alarmIntent(context, v.id, r.kind, v.nextDue));
                scheduled.add(ReminderPlanner.key(v.id, r.kind));
            }
        }
        prefs.edit().putStringSet(SCHEDULED, scheduled).commit();
        // An alarm that is late (Doze) was just cancelled above: show it now instead.
        for (Vaccination v : pending(context)) {
            int kind = ReminderPlanner.cancelledBeforeDelivery(
                    v.nextDue, v.id, previous, now, TimeZone.getDefault());
            if (kind != -1) {
                show(context, v.id, v.nextDue, kind);
            }
        }
        // Every change that reaches here (app start, restore, delete, reboot) covers both kinds.
        MedicineReminders.rescheduleAll(context);
    }

    /** Shows reminders whose 9 AM passed today while the phone was off. */
    static void showMissed(Context context) {
        for (Vaccination v : pending(context)) {
            int kind = ReminderPlanner.missedToday(
                    v.nextDue, System.currentTimeMillis(), TimeZone.getDefault());
            if (kind != -1) {
                show(context, v.id, v.nextDue, kind);
            }
        }
    }

    /** Shows the notification once, if the follow-up is still pending for that date. */
    static synchronized void show(Context context, long id, String due, int kind) {
        Vaccination match = null;
        for (Vaccination v : pending(context)) {
            if (v.id == id && v.nextDue.equals(due)) {
                match = v;
            }
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String shownKey = "shown:" + id + ":" + kind;
        if (match == null || due.equals(prefs.getString(shownKey, ""))) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        Intent open = new Intent(context, VaccinationListActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(FROM_NOTIFICATION, true);
        Context words = Lang.wrap(context);
        Notification.Builder builder = new Notification.Builder(context)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(words.getString(kind == ReminderPlanner.DAY_BEFORE
                        ? R.string.n_vaccine_tomorrow : R.string.n_vaccine_today))
                .setContentText(words.getString(R.string.n_vaccine_text, match.childName,
                        match.name, Dates.display(due)))
                .setContentIntent(PendingIntent.getActivity(context, 0, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true)
                .setDefaults(Notification.DEFAULT_ALL)
                // Keep health details off the lock screen.
                .setVisibility(Notification.VISIBILITY_PRIVATE);
        builder.setPublicVersion(Notifications.generic(context,
                words.getString(R.string.n_vaccine_public), CHANNEL,
                words.getString(R.string.n_vaccine_channel), 3));
        Notifications.applyChannel(manager, builder, CHANNEL,
                words.getString(R.string.n_vaccine_channel),
                3 /* IMPORTANCE_DEFAULT */);
        manager.notify((int) id, builder.build());
        prefs.edit().putString(shownKey, due).commit();
    }

    private static List<Vaccination> pending(Context context) {
        return VaccineSchedule.pending(new Repo(context).allVaccinations());
    }

    /** The data URI makes each (vaccination, kind) alarm distinct. */
    private static PendingIntent alarmIntent(Context context, long id, int kind, String due) {
        Intent intent = new Intent(context, AlarmReceiver.class)
                .setData(Uri.parse("kidsmed://reminder/" + id + "/" + kind))
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_KIND, kind)
                .putExtra(EXTRA_DUE, due);
        return PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
