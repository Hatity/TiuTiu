package org.natity.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import java.util.LinkedHashMap;
import java.util.Map;

/** 系统通知：新消息进通知栏，同一会话合并成一组；进入 App 自动申请权限 */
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
        NotificationChannel old = nm.getNotificationChannel(CHANNEL);
        if (old != null) return;

        NotificationChannel ch = new NotificationChannel(CHANNEL, "新消息", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("有人给你发消息时提醒");
        ch.enableVibration(true);
        ch.setShowBadge(true);
        android.net.Uri sound = Uri.parse(
                "android.resource://" + c.getPackageName() + "/raw/notify");
        ch.setSound(sound, new android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                .build());
        nm.createNotificationChannel(ch);
    }

    /** 是否已允许通知 */
    public static boolean allowed(Context c) {
        if (Build.VERSION.SDK_INT >= 33) {
            return c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.areNotificationsEnabled();
    }

    /**
     * 进入 App 时自动申请通知权限：
     * 首次弹系统授权框；被拒绝过则引导去设置页
     */
    public static void requestPermission(Activity a) {
        ensureChannel(a);
        if (allowed(a)) return;

        SharedPreferences sp = a.getSharedPreferences("perm", Context.MODE_PRIVATE);
        boolean asked = sp.getBoolean("notify_asked", false);

        if (Build.VERSION.SDK_INT >= 33) {
            if (!asked) {
                sp.edit().putBoolean("notify_asked", true).apply();
                a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 9001);
                return;
            }
            // 已经问过还没给 → 只提醒一次，之后从「我 → 检查更新」旁的设置里手动开
            if (!sp.getBoolean("notify_hint", false)) {
                sp.edit().putBoolean("notify_hint", true).apply();
                showSettingsDialog(a);
            }
            return;
        }

        // 8.0 以下或系统层面被关掉：同样只提醒一次
        if (!asked) {
            sp.edit().putBoolean("notify_asked", true).apply();
            showSettingsDialog(a);
        }
    }

    /** 授权结果回调：用户点了拒绝 */
    public static void onPermissionResult(Activity a, int requestCode, int[] grantResults) {
        if (requestCode != 9001) return;
        boolean ok = grantResults.length > 0
                && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
        if (ok) {
            Ui.toast(a, "已开启消息通知");
        } else {
            showSettingsDialog(a);
        }
    }

    private static void showSettingsDialog(Activity a) {
        if (a.isFinishing()) return;
        new AlertDialog.Builder(a)
                .setTitle("开启消息通知")
                .setMessage("不开通知的话，别人给你发消息你看不到提醒。\n\n"
                        + "点「去开启」，在系统设置里允许 TiuTiu 通知。")
                .setPositiveButton("去开启", (d, w) -> openSettings(a))
                .setNegativeButton("暂不", null)
                .show();
    }

    public static void openSettings(Activity a) {
        try {
            Intent i = new Intent();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                i.setAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                i.putExtra(Settings.EXTRA_APP_PACKAGE, a.getPackageName());
            } else {
                i.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                i.setData(Uri.parse("package:" + a.getPackageName()));
            }
            a.startActivity(i);
        } catch (Exception e) {
            try {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + a.getPackageName()));
                a.startActivity(i);
            } catch (Exception ignored) {}
        }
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
            if (nm == null || !allowed(c)) return;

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

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) b.setGroup(GROUP);
            if (!Sound.enabled(c)) b.setSound(null);
            nm.notify(chatId, b.build());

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
                if (!Sound.enabled(c)) sb.setSound(null);
                nm.notify(SUMMARY_ID, sb.build());
            }
        } catch (Exception ignored) {}
    }

    public static void clear(Context c, int chatId) {
        try {
            recent.remove(chatId);
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            nm.cancel(chatId);
            if (recent.isEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) nm.cancel(SUMMARY_ID);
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
