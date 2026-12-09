package org.natity.chat;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 界面小工具 */
public class Ui {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** 切回主线程 */
    public static void ui(Runnable r) { MAIN.post(r); }


    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    public static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static GradientDrawable roundStroke(int fill, int stroke, float radiusPx, int strokePx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        d.setStroke(strokePx, stroke);
        return d;
    }

    /** 用昵称首字生成头像 */
    public static Bitmap avatar(String name, int size, int seed) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        int[] palette = {0xFF4C8BF5, 0xFF34A853, 0xFFEA4335, 0xFFF5A623,
                         0xFF8E6BE8, 0xFF00A6A6, 0xFFE86B9E, 0xFF5B6B7C};
        int color = palette[Math.abs(seed) % palette.length];
        c.drawColor(color);
        String ch = (name == null || name.isEmpty()) ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setTextSize(size * 0.46f);
        p.setTextAlign(android.graphics.Paint.Align.CENTER);
        float y = size / 2f - (p.descent() + p.ascent()) / 2f;
        c.drawText(ch, size / 2f, y, p);
        return bmp;
    }

    public static String time(long ts) {
        if (ts <= 0) return "";
        long now = System.currentTimeMillis() / 1000;
        SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.getDefault());
        SimpleDateFormat md = new SimpleDateFormat("MM-dd", Locale.getDefault());
        SimpleDateFormat full = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        long delta = now - ts;
        if (delta < 60 * 60 * 24L && new SimpleDateFormat("yyyyMMdd", Locale.ROOT)
                .format(new Date(ts * 1000)).equals(new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new Date()))) {
            return hm.format(new Date(ts * 1000));
        }
        if (delta < 60 * 60 * 24 * 365L) return md.format(new Date(ts * 1000));
        return full.format(new Date(ts * 1000));
    }


    /** 聊天气泡上方的时间标签：今天显示 HH:mm，昨天显示「昨天 HH:mm」 */
    public static String timeLabel(long ts) {
        if (ts <= 0) return "";
        Date d = new Date(ts * 1000);
        SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.getDefault());
        String today = new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new Date());
        String day = new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(d);
        if (today.equals(day)) return hm.format(d);

        long yesterday = (System.currentTimeMillis() - 86400000L);
        String y = new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new Date(yesterday));
        if (y.equals(day)) return "昨天 " + hm.format(d);

        String year = new SimpleDateFormat("yyyy", Locale.ROOT).format(d);
        String nowYear = new SimpleDateFormat("yyyy", Locale.ROOT).format(new Date());
        SimpleDateFormat f = new SimpleDateFormat(
                year.equals(nowYear) ? "M月d日 HH:mm" : "yyyy年M月d日 HH:mm", Locale.getDefault());
        return f.format(d);
    }

    public static String size(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.ROOT, "%.1f KB", bytes / 1024f);
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1024f / 1024f);
    }

    public static String mimeOf(String name) {
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".gif")) return "image/gif";
        if (n.endsWith(".webp")) return "image/webp";
        if (n.endsWith(".pdf")) return "application/pdf";
        if (n.endsWith(".txt")) return "text/plain";
        if (n.endsWith(".zip")) return "application/zip";
        if (n.endsWith(".mp4")) return "video/mp4";
        if (n.endsWith(".mp3")) return "audio/mpeg";
        return "application/octet-stream";
    }
}
