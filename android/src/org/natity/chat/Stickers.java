package org.natity.chat;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 内置表情包：assets/stickers/*.png，首次发送时上传并缓存 file_id */
public class Stickers {

    public interface Sent { void ok(Models.Msg m); }

    private static List<String> cache;

    public static List<String> names(Context c) {
        if (cache != null) return cache;
        List<String> out = new ArrayList<>();
        try {
            String[] all = c.getAssets().list("stickers");
            if (all != null) {
                for (String s : all) if (s.endsWith(".png")) out.add(s);
            }
        } catch (Exception ignored) {}
        Collections.sort(out);
        cache = out;
        return out;
    }

    public static Bitmap bitmap(Context c, String name) {
        try (InputStream is = c.getAssets().open("stickers/" + name)) {
            return BitmapFactory.decodeStream(is);
        } catch (Exception e) {
            return Ui.avatar(name, 96, name.hashCode());
        }
    }

    private static byte[] bytes(Context c, String name) {
        try (InputStream is = c.getAssets().open("stickers/" + name)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    public static void send(Activity act, String name, int chatId, Sent done) {
        SharedPreferences sp = act.getSharedPreferences("natity_stickers", Context.MODE_PRIVATE);
        String cached = sp.getString(name, "");
        if (!cached.isEmpty()) {
            sendWith(act, chatId, cached, done);
            return;
        }
        byte[] data = bytes(act, name);
        if (data == null) { Ui.toast(act, "表情读取失败"); return; }
        Api.upload(name, "image/png", data, new Api.Cb() {
            @Override public void ok(JSONObject d) {
                String fid = d.optString("id");
                sp.edit().putString(name, fid).apply();
                sendWith(act, chatId, fid, done);
            }
            @Override public void err(String c, String m) { Ui.toast(act, m); }
        });
    }

    private static void sendWith(Activity act, int chatId, String fileId, Sent done) {
        Api.send(chatId, "sticker", "", fileId, new Api.Cb() {
            @Override public void ok(JSONObject d) {
                Models.Msg m = Models.Msg.parse(d);
                if (done != null) Ui.ui(() -> done.ok(m));
            }
            @Override public void err(String c, String m) { Ui.toast(act, m); }
        });
    }
}
