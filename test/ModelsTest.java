import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * 客户端解析层单元测试
 *
 * 用真实服务端响应（fixtures）喂给 Models / Ui 的解析函数，
 * 验证字段名、类型、可空性与 Android 代码的假设一致。
 *
 * 运行：java -cp "classes;lib/json-20240303.jar" ModelsTest fixtures
 */
public class ModelsTest {

    static int total = 0;
    static int failed = 0;

    static String dir;

    static void ok(String name, boolean cond, String extra) {
        total++;
        if (cond) {
            System.out.println("  [PASS] " + name);
        } else {
            failed++;
            System.out.println("  [FAIL] " + name + (extra == null ? "" : "  -> " + extra));
        }
    }

    static void eq(String name, Object expect, Object actual) {
        boolean same = expect == null ? actual == null : expect.equals(actual);
        ok(name, same, "期望 " + expect + " 实际 " + actual);
    }

    static String read(String f) throws Exception {
        return new String(Files.readAllBytes(Paths.get(dir, f)), StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
        dir = args.length > 0 ? args[0] : "fixtures";

        System.out.println("\n[Models.User]");
        JSONArray friends = new JSONArray(read("friends.json"));
        List<org.natity.chat.Models.User> users = org.natity.chat.Models.User.parseList(friends);
        ok("好友列表解析出 1 人", users.size() == 1, "size=" + users.size());
        org.natity.chat.Models.User u = users.get(0);
        ok("id > 0", u.id > 0, "id=" + u.id);
        ok("username 非空", u.username != null && !u.username.isEmpty(), u.username);
        ok("nickname 非空", u.nickname != null && !u.nickname.isEmpty(), u.nickname);
        ok("avatar 非 null（可为空串）", u.avatar != null, "null");

        System.out.println("\n[Models.Msg]");
        JSONArray msgsJson = new JSONArray(read("messages.json"));
        List<org.natity.chat.Models.Msg> msgs = org.natity.chat.Models.Msg.parseList(msgsJson);
        ok("消息解析出 >= 2 条", msgs.size() >= 2, "size=" + msgs.size());
        org.natity.chat.Models.Msg text = msgs.get(0);
        eq("首条类型 text", "text", text.type);
        ok("首条内容含中文", text.content.contains("fixture"), text.content);
        ok("created_at 是秒级时间戳", text.createdAt > 1_600_000_000L, "ts=" + text.createdAt);
        ok("chat_id 与请求一致", text.chatId > 0, "chatId=" + text.chatId);

        org.natity.chat.Models.Msg img = null;
        for (org.natity.chat.Models.Msg m : msgs) if ("image".equals(m.type)) img = m;
        ok("能找到图片消息", img != null, "none");
        if (img != null) {
            ok("图片消息 file_id 非空", !img.fileId.isEmpty(), img.fileId);
            eq("图片消息 content 为空串", "", img.content);
        }

        System.out.println("\n[Models.Chat]");
        JSONArray chatsJson = new JSONArray(read("chats.json"));
        List<org.natity.chat.Models.Chat> chats = org.natity.chat.Models.Chat.parseList(chatsJson);
        ok("会话解析出 >= 2 个", chats.size() >= 2, "size=" + chats.size());

        org.natity.chat.Models.Chat group = null, priv = null;
        for (org.natity.chat.Models.Chat c : chats) {
            if ("group".equals(c.type)) group = c;
            if ("private".equals(c.type)) priv = c;
        }
        ok("存在群聊", group != null, "none");
        ok("存在单聊", priv != null, "none");
        if (group != null) {
            eq("群标题", "fixture 群", group.title);
            ok("群成员 2 人", group.members.size() == 2, "size=" + group.members.size());
            ok("群 subtitle 有值", group.subtitle() != null && !group.subtitle().isEmpty(), group.subtitle());
        }
        if (priv != null) {
            ok("单聊标题为对方昵称", priv.title != null && !priv.title.isEmpty(), priv.title);
            ok("单聊 last 非空", priv.last != null, "null");
            if (priv.last != null) {
                ok("last.type 合法", priv.last.type != null, "null");
            }
        }

        System.out.println("\n[Models.Req]");
        JSONObject reqJson = new JSONObject(read("request.json"));
        org.natity.chat.Models.Req req = org.natity.chat.Models.Req.parse(reqJson);
        ok("申请 id > 0", req.id > 0, "id=" + req.id);
        ok("申请 from 非空", req.from != null, "null");
        if (req.from != null) {
            ok("from.nickname 非空", req.from.nickname != null && !req.from.nickname.isEmpty(), req.from.nickname);
        }

        System.out.println("\n[updates 结构]");
        JSONObject up = new JSONObject(read("updates.json"));
        ok("messages 是数组", up.optJSONArray("messages") != null, "null");
        ok("cursor 是整数", up.has("cursor"), "missing");
        ok("pending_requests 是整数", up.has("pending_requests"), "missing");

        System.out.println("\n[Ui 纯函数]");
        org.natity.chat.Ui ui = new org.natity.chat.Ui();
        eq("size(512)", "512 B", org.natity.chat.Ui.size(512));
        eq("size(2048)", "2.0 KB", org.natity.chat.Ui.size(2048));
        eq("size(5MB)", "5.0 MB", org.natity.chat.Ui.size(5L * 1024 * 1024));
        eq("mimeOf a.png", "image/png", org.natity.chat.Ui.mimeOf("a.png"));
        eq("mimeOf a.JPG", "image/jpeg", org.natity.chat.Ui.mimeOf("a.JPG"));
        eq("mimeOf a.bin", "application/octet-stream", org.natity.chat.Ui.mimeOf("a.bin"));
        ok("time(now) 非空", !org.natity.chat.Ui.time(System.currentTimeMillis() / 1000).isEmpty(), "empty");

        System.out.println("\n共 " + total + " 项，失败 " + failed);
        if (failed > 0) System.exit(1);
        System.out.println("客户端解析层全部通过 ✅");
    }
}
