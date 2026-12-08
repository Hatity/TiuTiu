package org.natity.chat;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 图片加载：内存 LRU + 磁盘缓存 */
public class ImageLoader {

    private static final LruCache<String, Bitmap> MEM =
            new LruCache<String, Bitmap>(8 * 1024 * 1024) {
                @Override protected int sizeOf(String k, Bitmap v) { return v.getByteCount(); }
            };

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);
    private static File cacheDir;

    public static void init(Context c) {
        cacheDir = new File(c.getCacheDir(), "img");
        if (!cacheDir.exists()) cacheDir.mkdirs();
    }

    private static String key(String url) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(url.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(url.hashCode());
        }
    }

    public static void load(String url, ImageView iv, int maxPx) {
        if (url == null || url.isEmpty()) return;
        iv.setTag(url);
        Bitmap mem = MEM.get(url);
        if (mem != null) { iv.setImageBitmap(mem); return; }
        iv.setImageDrawable(null);
        POOL.execute(() -> {
            Bitmap bmp = null;
            try {
                File f = new File(cacheDir, key(url));
                byte[] data;
                if (f.exists() && f.length() > 0) {
                    data = readFile(f);
                } else {
                    data = download(url);
                    if (data != null && data.length > 0) {
                        try (FileOutputStream fos = new FileOutputStream(f)) { fos.write(data); }
                    }
                }
                if (data != null) bmp = decode(data, maxPx);
            } catch (Exception ignored) {}
            final Bitmap out = bmp;
            if (out != null) {
                MEM.put(url, out);
                Api.ui(() -> {
                    if (url.equals(iv.getTag())) iv.setImageBitmap(out);
                });
            }
        });
    }

    private static byte[] readFile(File f) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (InputStream is = new java.io.FileInputStream(f)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }

    private static byte[] download(String url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (InputStream is = conn.getInputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static Bitmap decode(byte[] data, int maxPx) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        int scale = 1;
        while (o.outWidth / scale > maxPx || o.outHeight / scale > maxPx) scale *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = scale;
        return BitmapFactory.decodeByteArray(data, 0, data.length, o2);
    }

    /** 圆形头像加载 */
    public static long clearCache(android.content.Context c) {
        long freed = 0;
        try {
            java.io.File dir = new java.io.File(c.getCacheDir(), "img");
            if (dir.isDirectory()) {
                for (java.io.File f : dir.listFiles()) {
                    freed += f.length();
                    f.delete();
                }
            }
            MEM.evictAll();
        } catch (Exception ignored) {}
        return freed;
    }

    public static void loadCircle(String url, ImageView iv, int sizePx) {
        if (url == null || url.isEmpty()) return;
        final String key = url + "#circle@" + sizePx;
        iv.setTag(key);
        Bitmap cached = MEM.get(key);
        if (cached != null) { iv.setImageBitmap(cached); return; }

        POOL.execute(() -> {
            Bitmap out = null;
            try {
                File f = new File(cacheDir, key(url));
                byte[] data;
                if (f.exists() && f.length() > 0) {
                    data = readFile(f);
                } else {
                    data = download(url);
                    if (data != null && data.length > 0) {
                        try (FileOutputStream fos = new FileOutputStream(f)) { fos.write(data); }
                    }
                }
                if (data != null) {
                    Bitmap raw = decode(data, Math.max(sizePx * 2, 128));
                    if (raw != null) out = Avatar.circle(raw);
                }
            } catch (Exception ignored) {}
            final Bitmap bmp = out;
            if (bmp != null) {
                MEM.put(key, bmp);
                Api.ui(() -> {
                    if (key.equals(iv.getTag())) iv.setImageBitmap(bmp);
                });
            }
        });
    }
}
