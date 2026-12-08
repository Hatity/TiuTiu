package org.natity.chat;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 极简 HTTP 客户端：登录态、JSON、文件上传、后台线程 */
public class Api {

    private static final String TAG = "Api";
    public static String BASE = "https://natity.org";

    public static String token = "";
    public static JSONObject me = new JSONObject();

    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler UI = new Handler(Looper.getMainLooper());

    /** object 结果 */
    public interface Cb {
        void ok(JSONObject data);
        void err(String code, String msg);
    }

    /** array 结果 */
    public interface ArrCb {
        void ok(JSONArray data);
        void err(String code, String msg);
    }

    public interface RawCb {
        void ok(byte[] data, String mime, String name);
        void err(String msg);
    }

    // ---------------------------------------------------------------- 会话
    public static void load(Context c) {
        SharedPreferences sp = c.getSharedPreferences("natity", Context.MODE_PRIVATE);
        token = sp.getString("token", "");
        BASE = sp.getString("base", BASE);
        try { me = new JSONObject(sp.getString("me", "{}")); } catch (Exception ignored) {}
    }

    public static void save(Context c) {
        SharedPreferences sp = c.getSharedPreferences("natity", Context.MODE_PRIVATE);
        sp.edit().putString("token", token).putString("base", BASE)
          .putString("me", me.toString()).apply();
    }

    public static void logout(Context c) {
        token = "";
        me = new JSONObject();
        save(c);
    }

    public static String myNick() { return me.optString("nickname", "我"); }

    public static int myId() { return me.optInt("id", 0); }

    // ---------------------------------------------------------------- 核心
    private static JSONObject exec(String method, String path, JSONObject body,
                                   byte[] raw, String contentType) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(BASE + path).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("Accept", "application/json");
        if (!token.isEmpty()) conn.setRequestProperty("Authorization", "Bearer " + token);
        if (body != null) {
            byte[] b = body.toString().getBytes("UTF-8");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setFixedLengthStreamingMode(b.length);
            try (OutputStream os = conn.getOutputStream()) { os.write(b); }
        } else if (raw != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", contentType == null
                    ? "application/octet-stream" : contentType);
            conn.setFixedLengthStreamingMode(raw.length);
            try (OutputStream os = conn.getOutputStream()) { os.write(raw); }
        }
        int code = conn.getResponseCode();
        InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String text = readAll(is);
        conn.disconnect();
        if (text == null || text.isEmpty()) text = "{}";
        try {
            return new JSONObject(text);
        } catch (Exception e) {
            JSONObject o = new JSONObject();
            o.put("ok", false);
            o.put("error", "BAD_RESPONSE");
            o.put("message", "服务器返回异常 (HTTP " + code + ")");
            return o;
        }
    }

    static String readAll(InputStream is) {
        if (is == null) return "";
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (IOException e) {
            return "";
        }
    }

    private static void runObj(String method, String path, JSONObject body, Cb cb) {
        POOL.execute(() -> {
            try {
                JSONObject res = exec(method, path, body, null, null);
                if (res.optBoolean("ok")) {
                    JSONObject d = res.optJSONObject("data");
                    UI.post(() -> cb.ok(d == null ? new JSONObject() : d));
                } else {
                    String c = res.optString("error", "ERR");
                    String m = res.optString("message", "请求失败");
                    UI.post(() -> cb.err(c, m));
                }
            } catch (Exception e) {
                UI.post(() -> cb.err("NETWORK", "网络错误：" + e.getMessage()));
            }
        });
    }

    private static void runArr(String path, ArrCb cb) {
        POOL.execute(() -> {
            try {
                JSONObject res = exec("GET", path, null, null, null);
                if (res.optBoolean("ok")) {
                    JSONArray a = res.optJSONArray("data");
                    UI.post(() -> cb.ok(a == null ? new JSONArray() : a));
                } else {
                    String c = res.optString("error", "ERR");
                    String m = res.optString("message", "请求失败");
                    UI.post(() -> cb.err(c, m));
                }
            } catch (Exception e) {
                UI.post(() -> cb.err("NETWORK", "网络错误：" + e.getMessage()));
            }
        });
    }

    // ---------------------------------------------------------------- 接口
    public static void register(String u, String p, String nick, Cb cb) {
        JSONObject b = new JSONObject();
        try { b.put("username", u); b.put("password", p); b.put("nickname", nick); } catch (Exception ignored) {}
        runObj("POST", "/api/auth/register", b, cb);
    }

    public static void login(String u, String p, Cb cb) {
        JSONObject b = new JSONObject();
        try { b.put("username", u); b.put("password", p); } catch (Exception ignored) {}
        runObj("POST", "/api/auth/login", b, cb);
    }

    public static void logoutRemote() {
        runObj("POST", "/api/auth/logout", new JSONObject(), new Cb() {
            public void ok(JSONObject d) {}
            public void err(String c, String m) {}
        });
    }

    public static void me(Cb cb) { runObj("GET", "/api/me", null, cb); }

    public static void updateMe(JSONObject patch, Cb cb) { runObj("POST", "/api/me", patch, cb); }

    public static void searchUsers(String q, ArrCb cb) {
        try { runArr("/api/users/search?q=" + URLEncoder.encode(q, "UTF-8"), cb); }
        catch (Exception e) { cb.err("ENC", "编码失败"); }
    }

    public static void friends(ArrCb cb) { runArr("/api/friends", cb); }

    public static void friendRequest(int uid, String note, Cb cb) {
        JSONObject b = new JSONObject();
        try { b.put("user_id", uid); b.put("note", note); } catch (Exception ignored) {}
        runObj("POST", "/api/friends/request", b, cb);
    }

    public static void friendRequests(ArrCb cb) { runArr("/api/friends/requests", cb); }

    public static void respondRequest(int rid, boolean accept, Cb cb) {
        JSONObject b = new JSONObject();
        try { b.put("request_id", rid); b.put("accept", accept); } catch (Exception ignored) {}
        runObj("POST", "/api/friends/respond", b, cb);
    }

    public static void chats(ArrCb cb) { runArr("/api/chats", cb); }

    public static void privateChat(int uid, Cb cb) {
        JSONObject b = new JSONObject();
        try { b.put("user_id", uid); } catch (Exception ignored) {}
        runObj("POST", "/api/chats/private", b, cb);
    }

    public static void groupChat(String title, JSONArray members, Cb cb) {
        JSONObject b = new JSONObject();
        try { b.put("title", title); b.put("member_ids", members); } catch (Exception ignored) {}
        runObj("POST", "/api/chats/group", b, cb);
    }

    public static void chatDetail(int cid, Cb cb) { runObj("GET", "/api/chats/" + cid, null, cb); }

    public static void messages(int cid, int afterId, ArrCb cb) {
        String q = afterId > 0 ? ("?after_id=" + afterId + "&limit=100") : "?limit=50";
        runArr("/api/chats/" + cid + "/messages" + q, cb);
    }

    public static void send(int cid, String type, String content, String fileId, Cb cb) {
        JSONObject b = new JSONObject();
        try {
            b.put("type", type);
            b.put("content", content == null ? "" : content);
            b.put("file_id", fileId == null ? "" : fileId);
        } catch (Exception ignored) {}
        runObj("POST", "/api/chats/" + cid + "/messages", b, cb);
    }

    public static void addMembers(int cid, JSONArray ids, Cb cb) {
        JSONObject b = new JSONObject();
        try { b.put("user_ids", ids); } catch (Exception ignored) {}
        runObj("POST", "/api/chats/" + cid + "/members", b, cb);
    }

    public static void updates(int cursor, Cb cb) {
        runObj("GET", "/api/updates?cursor=" + cursor, null, cb);
    }

    // ---------------------------------------------------------------- 上传下载
    public static void upload(String name, String mime, byte[] data, Cb cb) {
        POOL.execute(() -> {
            try {
                String path = "/api/upload?name=" + URLEncoder.encode(name, "UTF-8")
                        + "&mime=" + URLEncoder.encode(mime, "UTF-8");
                JSONObject res = exec("POST", path, null, data, mime);
                if (res.optBoolean("ok")) {
                    JSONObject d = res.optJSONObject("data");
                    UI.post(() -> cb.ok(d));
                } else {
                    String m = res.optString("message", "上传失败");
                    UI.post(() -> cb.err("UPLOAD", m));
                }
            } catch (Exception e) {
                UI.post(() -> cb.err("UPLOAD", "上传失败：" + e.getMessage()));
            }
        });
    }

    public static void download(String fileId, RawCb cb) {
        POOL.execute(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(BASE + "/api/files/" + fileId).openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(60000);
                byte[] data;
                try (InputStream is = conn.getInputStream()) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                    data = bos.toByteArray();
                }
                String mime = conn.getContentType();
                String disp = conn.getHeaderField("Content-Disposition");
                String name = fileId;
                if (disp != null && disp.contains("''")) name = disp.substring(disp.indexOf("''") + 2);
                final String fName = name;
                final String fMime = mime;
                UI.post(() -> cb.ok(data, fMime, fName));
            } catch (Exception e) {
                Log.w(TAG, "download", e);
                UI.post(() -> cb.err("下载失败：" + e.getMessage()));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    public static String fileUrl(String id) { return BASE + "/api/files/" + id; }

    public static void ui(Runnable r) { UI.post(r); }
}
