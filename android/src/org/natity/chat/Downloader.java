package org.natity.chat;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;

/** 把服务器文件保存到手机「下载」目录 */
public class Downloader {

    public static void save(Context c, String fileId, String name) {
        Ui.toast(c, "开始下载…");
        Api.download(fileId, new Api.RawCb() {
            @Override public void ok(byte[] data, String mime, String serverName) {
                String fileName = (name == null || name.isEmpty()) ? serverName : name;
                try {
                    if (Build.VERSION.SDK_INT >= 29) {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                        v.put(MediaStore.Downloads.MIME_TYPE, Ui.mimeOf(fileName));
                        Uri uri = c.getContentResolver()
                                .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                        if (uri == null) throw new RuntimeException("无法写入下载目录");
                        try (java.io.OutputStream os = c.getContentResolver().openOutputStream(uri)) {
                            os.write(data);
                        }
                        Ui.toast(c, "已保存到下载：" + fileName);
                    } else {
                        File dir = new File(Environment.getExternalStoragePublicDirectory(
                                Environment.DIRECTORY_DOWNLOADS), "TiuTiu");
                        if (!dir.exists()) dir.mkdirs();
                        File f = new File(dir, fileName);
                        try (FileOutputStream fos = new FileOutputStream(f)) { fos.write(data); }
                        Ui.toast(c, "已保存：" + f.getAbsolutePath());
                    }
                } catch (Exception e) {
                    Ui.toast(c, "保存失败：" + e.getMessage());
                }
            }
            @Override public void err(String msg) { Ui.toast(c, msg); }
        });
    }
}
