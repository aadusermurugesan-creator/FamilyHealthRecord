package com.tsi.kidsmed.reminder;

import com.tsi.kidsmed.Lang;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import android.util.Log;

import com.tsi.kidsmed.R;

/** Shared notification setup. */
final class Notifications {
    private Notifications() { }

    /** What a locked phone shows: no names, medicines or vaccines. */
    static Notification generic(Context context, String title, String channel,
            String channelName, int importance) {
        Notification.Builder builder = new Notification.Builder(context)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(Lang.wrap(context).getString(R.string.n_unlock));
        applyChannel((NotificationManager) context.getSystemService(
                Context.NOTIFICATION_SERVICE), builder, channel, channelName, importance);
        return builder.build();
    }

    /** Notification channels are required from API 26; reached by reflection (compile SDK 23). */
    static void applyChannel(NotificationManager manager, Notification.Builder builder,
            String id, String name, int importance) {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }
        try {
            Class<?> channelClass = Class.forName("android.app.NotificationChannel");
            Object channel = channelClass
                    .getConstructor(String.class, CharSequence.class, int.class)
                    .newInstance(id, name, importance);
            NotificationManager.class.getMethod("createNotificationChannel", channelClass)
                    .invoke(manager, channel);
            Notification.Builder.class.getMethod("setChannelId", String.class)
                    .invoke(builder, id);
        } catch (ReflectiveOperationException e) {
            Log.e("Notifications", "Could not create the notification channel", e);
        }
    }
}
