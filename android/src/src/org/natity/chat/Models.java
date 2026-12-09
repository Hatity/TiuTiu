package org.natity.chat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 数据模型 */
public class Models {

    public static class User {
        public int id;
        public String username = "";
        public String nickname = "";
        public String avatar = "";
        public boolean isFriend;
        public String role = "user";
        public String no = "";

        public static User parse(JSONObject o) {
            User u = new User();
            u.id = o.optInt("id");
            u.username = o.optString("username");
            u.nickname = o.optString("nickname", u.username);
            u.avatar = o.optString("avatar");
            u.isFriend = o.optBoolean("is_friend", false);
            u.role = o.optString("role", "user");
            u.no = o.optString("no", "");
            if (u.no.isEmpty()) {
                String n = o.optString("number", "");
                u.no = n.startsWith("S") ? n.substring(1) : n;
            }
            return u;
        }

        public static List<User> parseList(JSONArray arr) {
            List<User> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) out.add(parse(arr.optJSONObject(i)));
            return out;
        }
    }

    public static class Msg {
        public int id;
        public int chatId;
        public int senderId;
        public String type = "text";
        public String content = "";
        public String fileId = "";
        public long createdAt;
        public int recalled;
        public String senderName = "";

        public static Msg parse(JSONObject o) {
            Msg m = new Msg();
            m.id = o.optInt("id");
            m.chatId = o.optInt("chat_id");
            m.senderId = o.optInt("sender_id");
            m.type = o.optString("type", "text");
            m.content = o.optString("content");
            m.fileId = o.optString("file_id");
            m.createdAt = o.optLong("created_at");
            m.recalled = o.optInt("recalled", 0);
            m.senderName = o.optString("sender_nick", "");
            return m;
        }

        public static List<Msg> parseList(JSONArray arr) {
            List<Msg> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(parse(o));
            }
            return out;
        }
    }

    public static class Chat {
        public int id;
        public String type = "private";
        public String title = "";
        public int ownerId;
        public long updatedAt;
        public List<User> members = new ArrayList<>();
        public Msg last;
        public String notice = "";

        public static Chat parse(JSONObject o) {
            Chat c = new Chat();
            c.id = o.optInt("id");
            c.type = o.optString("type", "private");
            c.title = o.optString("title");
            c.notice = o.optString("notice");
            c.ownerId = o.optInt("owner_id");
            c.updatedAt = o.optLong("updated_at");
            JSONArray ms = o.optJSONArray("members");
            if (ms != null) c.members = User.parseList(ms);
            JSONObject l = o.optJSONObject("last");
            if (l != null) c.last = Msg.parse(l);
            return c;
        }

        public static List<Chat> parseList(JSONArray arr) {
            List<Chat> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(parse(o));
            }
            return out;
        }

        public String subtitle() {
            if (last == null) return "暂无消息";
            switch (last.type) {
                case "image": return "[图片]";
                case "sticker": return "[表情]";
                case "file": return "[文件]";
                case "system": return last.content;
                default: return last.content;
            }
        }
    }

    public static class Req {
        public int id;
        public User from;
        public String note = "";

        public static Req parse(JSONObject o) {
            Req r = new Req();
            r.id = o.optInt("id");
            JSONObject u = o.optJSONObject("from");
            if (u != null) r.from = User.parse(u);
            r.note = o.optString("note");
            return r;
        }
    }
}
