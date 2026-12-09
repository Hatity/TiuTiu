package org.natity.chat;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** 系统通知：有新消息时弹到系统通知栏 */
public class Notifier {

    private static final String CHANNEL = "tiutiu_messages";
    private static int seq = 1000;

    public static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "新消息", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("有人给你发消息时提醒");
        ch.enableVibration(true);
        ch.setShowBadge(true);
        android.net.Uri sound = android.net.Uri.parse(
                "android.resource://" + c.getPackageName() + "/raw/notify");
        ch.setSound(sound, new android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                .build());
        nm.createNotificationChannel(ch);
    }

    public static void post(Context c, int chatId, String title, String body, boolean group) {
        try {
            ensureChannel(c);
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            Intent i = new Intent(c, ChatActivity.class);
            i.putExtra("chat_id", chatId);
            i.putExtra("title", title);
            i.putExtra("group", group);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, chatId, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Notification.Builder(c, CHANNEL)
                    : new Notification.Builder(c);

            b.setSmallIcon(R.drawable.ic_tab_chat)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .setShowWhen(true)
                    .setContentIntent(pi);

            if (!Sound.enabled(c)) {
                b.setSound(null);
            } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                b.setSound(android.net.Uri.parse(
                        "android.resource://" + c.getPackageName() + "/raw/notify"));
            }

            nm.notify(chatId, b.build());
        } catch (Exception ignored) {}
    }

    public static void clear(Context c, int chatId) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(chatId);
        } catch (Exception ignored) {}
    }
}
