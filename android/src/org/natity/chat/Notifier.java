package org.natity.chat;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.LinkedHashMap;
import java.util.Map;

/** 系统通知：新消息进通知栏，同一会话合并成一组 */
public class Notifier {

    private static final String CHANNEL = "tiutiu_messages";
    private static final String GROUP = "tiutiu_group";
    private static final int SUMMARY_ID = 99001;

    /** chatId -> [title, body] */
    private static final LinkedHashMap<Integer, String[]> recent = new LinkedHashMap<>();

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

    private static PendingIntent openChat(Context c, int chatId, String title, boolean group) {
        Intent i = new Intent(c, ChatActivity.class);
        i.putExtra("chat_id", chatId);
        i.putExtra("title", title);
        i.putExtra("group", group);
        i.putExtra("is_group", group);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, chatId, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void post(Context c, int chatId, String title, String body, boolean group) {
        try {
            ensureChannel(c);
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            recent.remove(chatId);
            recent.put(chatId, new String[]{title, body});
            while (recent.size() > 5) {
                Integer first = recent.keySet().iterator().next();
                recent.remove(first);
            }

            Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Notification.Builder(c, CHANNEL)
                    : new Notification.Builder(c);

            b.setSmallIcon(R.drawable.ic_tab_chat)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .setShowWhen(true)
                    .setContentIntent(openChat(c, chatId, title, group));

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                b.setGroup(GROUP);
            }
            applySound(c, b);
            nm.notify(chatId, b.build());

            // 合并摘要
            if (recent.size() > 1 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                Notification.InboxStyle inbox = new Notification.InboxStyle();
                int shown = 0;
                String last = "";
                for (Map.Entry<Integer, String[]> e : recent.entrySet()) {
                    String[] v = e.getValue();
                    inbox.addLine(v[0] + "：" + v[1]);
                    last = v[1];
                    shown++;
                }
                inbox.setBigContentTitle(shown + " 个会话有新消息").setSummaryText(last);

                Notification.Builder sb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                        ? new Notification.Builder(c, CHANNEL)
                        : new Notification.Builder(c);
                sb.setSmallIcon(R.drawable.ic_tab_chat)
                        .setContentTitle(shown + " 个会话有新消息")
                        .setContentText(last)
                        .setStyle(inbox)
                        .setAutoCancel(true)
                        .setGroup(GROUP)
                        .setGroupSummary(true);
                applySound(c, sb);
                nm.notify(SUMMARY_ID, sb.build());
            }
        } catch (Exception ignored) {}
    }

    private static void applySound(Context c, Notification.Builder b) {
        if (Sound.enabled(c)) return;
        b.setSound(null);
    }

    public static void clear(Context c, int chatId) {
        try {
            recent.remove(chatId);
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            nm.cancel(chatId);
            if (recent.isEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                nm.cancel(SUMMARY_ID);
            }
        } catch (Exception ignored) {}
    }

    public static void clearAll(Context c) {
        try {
            recent.clear();
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancelAll();
        } catch (Exception ignored) {}
    }
}
