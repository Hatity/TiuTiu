package org.natity.chat;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.widget.ImageView;

import java.util.HashMap;
import java.util.Map;

/** 头像加载：优先服务器图片，没有就退化为首字色块 */
public class Avatar {

    private static final Map<Integer, String> URLS = new HashMap<>();
    private static final Map<Integer, String> NAMES = new HashMap<>();

    /** 用会话成员刷新本地缓存 */
    public static void learn(java.util.List<Models.User> members) {
        if (members == null) return;
        for (Models.User u : members) {
            if (u == null) continue;
            URLS.put(u.id, u.avatar == null ? "" : u.avatar);
            NAMES.put(u.id, u.nickname);
        }
    }

    public static void remember(Models.User u) {
        if (u == null) return;
        URLS.put(u.id, u.avatar == null ? "" : u.avatar);
        NAMES.put(u.id, u.nickname);
    }

    public static String urlOf(int id) {
        String a = URLS.get(id);
        return a == null ? "" : a;
    }

    public static String nameOf(int id, String fallback) {
        String n = NAMES.get(id);
        return (n == null || n.isEmpty()) ? fallback : n;
    }

    /** 绑定头像到 ImageView */
    public static void bind(Context c, ImageView iv, int userId, String name, String avatar, int sizeDp) {
        int px = Ui.dp(c, sizeDp);
        String url = (avatar == null || avatar.isEmpty()) ? urlOf(userId) : avatar;
        if (url != null && !url.isEmpty()) {
            String full = url.startsWith("http") ? url : Api.Base() + url;
            ImageLoader.loadCircle(full, iv, px);
            // 下载完成前先放一个占位，避免空白
            if (iv.getDrawable() == null) {
                iv.setImageBitmap(Ui.avatar(name, px, userId));
            }
        } else {
            iv.setImageBitmap(Ui.avatar(name, px, userId));
        }
    }

    public static void bind(Context c, ImageView iv, Models.User u, int sizeDp) {
        if (u == null) {
            iv.setImageBitmap(Ui.avatar("?", Ui.dp(c, sizeDp), 0));
            return;
        }
        bind(c, iv, u.id, u.nickname, u.avatar, sizeDp);
    }

    /** 圆形裁剪 */
    public static Bitmap circle(Bitmap src) {
        int size = Math.min(src.getWidth(), src.getHeight());
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        BitmapShader shader = new BitmapShader(
                Bitmap.createScaledBitmap(src, size, size, true),
                Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        p.setShader(shader);
        float r = size / 2f;
        c.drawCircle(r, r, r, p);
        return out;
    }
}
