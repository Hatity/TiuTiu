package org.natity.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

import org.json.JSONObject;

/** 检查更新：发现新版本 → 下载 → 安装（带浏览器兜底） */
public class Updater {

    public static final String APK_URL = "https://tt.natity.org/download/TiuTiu.apk";
    public static final String META_URL = "https://tt.natity.org/download/apk.json";

    public static String currentVersion(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    private static int[] parse(String v) {
        String[] p = v.replaceAll("[^0-9.]", "").split("\\.");
        int[] out = new int[3];
        for (int i = 0; i < 3 && i < p.length; i++) {
            try { out[i] = Integer.parseInt(p[i]); } catch (Exception ignored) {}
        }
        return out;
    }

    public static boolean newer(String remote, String local) {
        int[] a = parse(remote), b = parse(local);
        for (int i = 0; i < 3; i++) if (a[i] != b[i]) return a[i] > b[i];
        return false;
    }

    public static void check(Context c, Callback cb) {
        Api.getAbsolute(META_URL, new Api.Cb() {
            @Override public void ok(JSONObject d) {
                String remote = d.optString("version", "");
                String local = currentVersion(c);
                if (!remote.isEmpty() && newer(remote, local)) cb.found(remote);
                else cb.none();
            }
            @Override public void err(String code, String msg) { cb.none(); }
        });
    }

    public interface Callback {
        void found(String version);
        void none();
    }

    public static void prompt(Activity a, String version) {
        new AlertDialog.Builder(a)
                .setTitle("发现新版本 " + version)
                .setMessage("当前版本 " + currentVersion(a)
                        + "\n\n点「立即更新」会自动下载并在通知栏提示安装。")
                .setPositiveButton("立即更新", (d, w) -> download(a))
                .setNegativeButton("稍后", null)
                .show();
    }

    /** 直接跳浏览器下载，最稳的兜底 */
    public static void openBrowser(Activity a) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(APK_URL));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            Ui.toast(a, "已打开浏览器，下载完成后点安装");
        } catch (Exception e) {
            Ui.toast(a, "打不开浏览器，请手动访问 tt.natity.org");
        }
    }

    private static void fail(Activity a, String msg) {
        new AlertDialog.Builder(a)
                .setTitle("自动更新失败")
                .setMessage(msg)
                .setPositiveButton("用浏览器下载", (d, w) -> openBrowser(a))
                .setNegativeButton("取消", null)
                .show();
    }

    private static void download(Activity a) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
                new AlertDialog.Builder(a)
                        .setTitle("需要安装权限")
                        .setMessage("请允许 TiuTiu 安装应用，再回来点更新。")
                        .setPositiveButton("去设置", (d, w) -> {
                            try {
                                Intent i = new Intent(
                                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:" + a.getPackageName()));
                                a.startActivity(i);
                            } catch (Exception e) {
                                openBrowser(a);
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
                return;
            }

            final DownloadManager dm =
                    (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm == null) { fail(a, "系统下载服务不可用"); return; }

            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(APK_URL));
            req.setTitle("TiuTiu 更新 " + currentVersion(a));
            req.setDescription("正在下载新版本，完成后点通知安装");
            req.setMimeType("application/vnd.android.package-archive");
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            // 存到应用私有外部目录，不需要 WRITE_EXTERNAL_STORAGE
            req.setDestinationInExternalFilesDir(a, Environment.DIRECTORY_DOWNLOADS, "TiuTiu.apk");
            req.setAllowedOverRoaming(true);

            final long id = dm.enqueue(req);
            Ui.toast(a, "开始下载，完成后点通知栏「TiuTiu 更新」安装");

            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    if (!DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(i.getAction())) return;
                    long done = i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                    if (done != id) return;
                    try { c.unregisterReceiver(this); } catch (Exception ignored) {}
                    openInstaller(c, dm, id);
                }
            };
            IntentFilter f = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
            if (Build.VERSION.SDK_INT >= 33) {
                a.registerReceiver(receiver, f, Context.RECEIVER_EXPORTED);
            } else {
                a.registerReceiver(receiver, f);
            }
        } catch (Exception e) {
            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (msg.contains("WRITE_EXTERNAL_STORAGE") || msg.contains("permission")) {
                msg = "系统不允许写入存储，改用浏览器下载即可。";
            }
            fail(a, "下载失败：" + e.getClass().getSimpleName() + "\n" + msg);
        }
    }

    private static void openInstaller(Context c, DownloadManager dm, long id) {
        // 优先用下载管理器给的 content:// URI
        try {
            Uri uri = dm.getUriForDownloadedFile(id);
            if (uri != null) {
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(uri, "application/vnd.android.package-archive");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
                return;
            }
        } catch (Exception ignored) {}

        // 兜底：打开系统下载列表，用户点一下即可安装
        try {
            Intent i = new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            Ui.toast(c, "已下载完成，请在下载列表里点 TiuTiu.apk 安装");
        } catch (Exception e) {
            Ui.toast(c, "已下载到「下载」目录，请手动打开 TiuTiu.apk 安装");
        }
    }
}
