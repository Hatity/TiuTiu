package org.natity.chat;

import android.app.AlertDialog;
import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/** 管理后台：顶部五个页签 —— 用户管理 / 群聊 / 私聊 / 举报 / 服务 */
public class AdminPanelActivity extends Activity {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout content;
    private LinearLayout tabBar;
    private final String[] tabs = {"用户管理", "群聊", "私聊", "举报", "服务"};
    private int current = 0;

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        ImageLoader.init(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF2F3F5);

        // 头部
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setBackgroundColor(Color.WHITE);
        head.setPadding(dp(14), dp(18), dp(14), dp(10));

        final android.widget.ImageView avatarView = new android.widget.ImageView(this);
        int avSize = dp(46);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(avSize, avSize);
        alp.setMargins(0, 0, 0, dp(8));
        avatarView.setLayoutParams(alp);
        Avatar.bind(this, avatarView, Api.myId(), Api.myNick(), Api.me.optString("avatar"), 46);
        avatarView.setOnClickListener(v -> pickAvatar(avatarView));
        head.addView(avatarView);

        TextView avatarHint = new TextView(this);
        avatarHint.setText("点击头像可更换");
        avatarHint.setTextSize(10.5f);
        avatarHint.setTextColor(0xFF7C838D);
        avatarHint.setPadding(0, 0, 0, dp(8));
        head.addView(avatarHint);

        TextView title = new TextView(this);
        title.setText("管理后台");
        title.setTextSize(19);
        title.setTypeface(null, 1);
        title.setTextColor(0xFF101114);
        head.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Mialow · 最高权限 · 用户 " + "—");
        sub.setTextSize(11.5f);
        sub.setTextColor(0xFF7C838D);
        sub.setPadding(0, dp(2), 0, dp(10));
        head.addView(sub);

        Api.adminOverview(new Api.Cb() {
            @Override public void ok(JSONObject d) {
                sub.setText("Mialow · 最高权限 · 用户 " + d.optInt("users")
                        + " · 会话 " + d.optInt("chats")
                        + " · 消息 " + d.optInt("messages"));
            }
            @Override public void err(String c, String m) { }
        });

        // 发布通知
        TextView notice = new TextView(this);
        notice.setText("发布通知");
        notice.setTextSize(12.5f);
        notice.setTextColor(0xFFFFFFFF);
        notice.setGravity(Gravity.CENTER);
        notice.setPadding(dp(14), dp(7), dp(14), dp(7));
        notice.setBackgroundColor(0xFF0A84FF);
        android.widget.LinearLayout.LayoutParams nlp =
                new android.widget.LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.setMargins(0, dp(4), 0, dp(10));
        notice.setLayoutParams(nlp);
        notice.setOnClickListener(v -> sendNotice());
        head.addView(notice);

        // 页签
        tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        head.addView(tabBar);
        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(tabs[i]);
            t.setTextSize(13);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(9), 0, dp(9));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tabBar.addView(t, lp);
            t.setOnClickListener(v -> selectTab(idx));
        }
        root.addView(head);

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(12), dp(12), dp(24));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        selectTab(0);
    }

    private void selectTab(int idx) {
        current = idx;
        for (int i = 0; i < tabBar.getChildCount(); i++) {
            TextView t = (TextView) tabBar.getChildAt(i);
            boolean on = i == idx;
            t.setTextColor(on ? 0xFF0A84FF : 0xFF7C838D);
            t.setTypeface(null, on ? 1 : 0);
        }
        content.removeAllViews();
        switch (idx) {
            case 0: buildUsers(); break;
            case 1: buildChats("group"); break;
            case 2: buildChats("private"); break;
            case 3: buildReports(); break;
            default: buildService(); break;
        }
    }

    // ------------------------------------------------------------ 用户管理
    private void buildUsers() {
        LinearLayout create = card("新建账号");
        content.addView(create);

        // 头像
        LinearLayout avRow = new LinearLayout(this);
        avRow.setOrientation(LinearLayout.HORIZONTAL);
        avRow.setGravity(Gravity.CENTER_VERTICAL);
        avRow.setPadding(0, dp(4), 0, dp(10));

        createAvatar = new android.widget.ImageView(this);
        int avSize = dp(56);
        createAvatar.setLayoutParams(new LinearLayout.LayoutParams(avSize, avSize));
        createAvatar.setImageBitmap(Avatar.circle(
                Ui.avatar("新", avSize, 1)));
        createAvatar.setOnClickListener(v -> pickCreateAvatar());
        avRow.addView(createAvatar);

        TextView avHint = new TextView(this);
        avHint.setText("  点击选择头像（可不设）");
        avHint.setTextSize(12);
        avHint.setTextColor(0xFF7C838D);
        avRow.addView(avHint);
        create.addView(avRow);

        final EditText cu = field(create, "名字（2-15 字）");
        final EditText cn = field(create, "#号（留空自动分配）");
        final EditText cp = field(create, "密码（≥6 位）");

        Button cb = primary(create, "创建账号");
        cb.setOnClickListener(v -> {
            String u = cu.getText().toString().trim();
            String num = cn.getText().toString().trim();
            String p = cp.getText().toString().trim();
            if (u.isEmpty() || p.isEmpty()) { toast("名字和密码必填"); return; }
            Api.pendingAvatar = createAvatarPath;
            Api.pendingNumber = num;
            cb.setEnabled(false);
            Api.adminCreateUser(u, p, "", new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    cb.setEnabled(true);
                    cu.setText(""); cn.setText(""); cp.setText("");
                    createAvatarPath = "";
                    Api.pendingAvatar = "";
                    Api.pendingNumber = "";
                    createAvatar.setImageBitmap(Avatar.circle(
                            Ui.avatar("新", avSize, 1)));
                    toast("已创建 " + d.optString("nickname") + "  #" + d.optString("no"));
                    selectTab(0);
                }
                @Override public void err(String code, String msg) {
                    cb.setEnabled(true);
                    toast(msg);
                }
            });
        });

        LinearLayout box = card("用户列表");
        content.addView(box);
        final EditText search = field(box, "搜索名字或 #号");

        final String[] sortKey = {"number_asc"};
        LinearLayout sortBar = new LinearLayout(this);
        sortBar.setOrientation(LinearLayout.HORIZONTAL);
        String[][] sorts = {{"#号↑", "number_asc"}, {"#号↓", "number_desc"},
                            {"名字↑", "name_asc"}, {"名字↓", "name_desc"}};
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (String[] st : sorts) {
            Button b = tiny(st[0], 0xFFEDEFF3, 0xFF101114);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1f);
            lp.setMargins(0, 0, dp(6), dp(8));
            sortBar.addView(b, lp);
            b.setOnClickListener(v -> {
                sortKey[0] = st[1];
                loadUsers(list, search.getText().toString().trim(), sortKey[0]);
            });
        }
        box.addView(sortBar);
        box.addView(list);
        loadUsers(list, "", "number_asc");
    }

    private void loadUsers(LinearLayout box, String q, String sort) {
        box.removeAllViews();
        box.addView(small("加载中…"));
        Api.adminUsersSorted(q, sort, new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                box.removeAllViews();
                if (a.length() == 0) { box.addView(small("没有用户")); return; }
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o != null) box.addView(userRow(o));
                }
            }
            @Override public void err(String c, String m) { box.removeAllViews(); box.addView(small(m)); }
        });
    }

    private View userRow(JSONObject u) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(8), 0, dp(8));

        // ---- 第一行：头像 + 名字 + #号 + 状态
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        android.widget.ImageView av = new android.widget.ImageView(this);
        int avs = dp(40);
        LinearLayout.LayoutParams avlp = new LinearLayout.LayoutParams(avs, avs);
        avlp.setMargins(0, 0, dp(10), 0);
        av.setLayoutParams(avlp);
        Avatar.bind(this, av, u.optInt("id"), u.optString("nickname"),
                u.optString("avatar"), 40);
        row.addView(av);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        String role = u.optString("role", "user");
        String no = u.optString("no", u.optString("number"));
        if (no.isEmpty()) no = "—";

        TextView name = new TextView(this);
        name.setText(u.optString("nickname") + "   #" + no);
        name.setTextSize(14.5f);
        name.setTextColor(0xFF101114);
        name.setTypeface(null, 1);
        col.addView(name);

        TextView meta = new TextView(this);
        int banned = u.optInt("banned"), muted = u.optInt("muted");
        String tag = "admin".equals(role) ? " · 管理员"
                : "service".equals(role) ? " · 官方" : "";
        meta.setText((banned == 1 ? "已封禁" : muted == 1 ? "已禁言" : "正常") + tag);
        meta.setTextSize(11);
        meta.setTextColor(banned == 1 ? 0xFFD93025 : muted == 1 ? 0xFFE8A33D : 0xFF7C838D);
        meta.setPadding(0, dp(2), 0, 0);
        col.addView(meta);
        row.addView(col);
        wrap.addView(row);

        if ("admin".equals(role) || "service".equals(role)) {
            return wrap;
        }

        // ---- 第二行：操作按钮
        final int target = u.optInt("id");
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(34));
        alp.setMargins(dp(50), dp(6), 0, 0);
        actions.setLayoutParams(alp);

        Button mute = tiny(muted == 1 ? "解禁言" : "禁言", 0xFFE8A33D);
        Button ban = tiny(banned == 1 ? "解封" : "封禁",
                banned == 1 ? 0xFF18A058 : 0xFFD93025);
        Button del = tiny("删除", 0xFF8A8F98);

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, dp(34), 1f);
        blp.setMargins(0, 0, dp(6), 0);
        actions.addView(mute, blp);
        actions.addView(ban, new LinearLayout.LayoutParams(0, dp(34), 1f));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, dp(34), 1f);
        dlp.setMargins(dp(6), 0, 0, 0);
        actions.addView(del, dlp);
        wrap.addView(actions);

        mute.setOnClickListener(v -> {
            if (muted == 1) {
                Api.adminUnmute(target, new Api.Cb() {
                    @Override public void ok(JSONObject d) { toast("已解禁言"); selectTab(0); }
                    @Override public void err(String c, String m) { toast(m); }
                });
            } else {
                muteDialog(target, u.optString("nickname"));
            }
        });

        ban.setOnClickListener(v -> {
            if (banned == 1) {
                Api.adminBan(target, "ban", "", 0, new Api.Cb() {
                    @Override public void ok(JSONObject d) { toast("已解封"); selectTab(0); }
                    @Override public void err(String c, String m) { toast(m); }
                });
            } else {
                banDialog(target, u.optString("nickname"));
            }
        });

        del.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("删除账号")
                .setMessage("确定删除「" + u.optString("nickname") + "」？\n\n"
                        + "该账号会被移出所有会话并永久停用，名字可以重新使用。")
                .setPositiveButton("删除", (d, w) -> Api.adminDelete(target, new Api.Cb() {
                    @Override public void ok(JSONObject x) { toast("已删除"); selectTab(0); }
                    @Override public void err(String c, String m) { toast(m); }
                }))
                .setNegativeButton("取消", null).show());

        return wrap;
    }

    // ------------------------------------------------------------ 群聊 / 私聊

    // ------------------------------------------------------------ 建号头像 / 通知 / 封禁 / 禁言
    private android.widget.ImageView createAvatar;
    private String createAvatarPath = "";
    private static final int REQ_CREATE_AVATAR = 7001;

    private void pickCreateAvatar() {
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        startActivityForResult(android.content.Intent.createChooser(i, "选择头像"), REQ_CREATE_AVATAR);
    }

    private void handleCreateAvatar(int res, android.content.Intent data) {
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        try (java.io.InputStream is = getContentResolver().openInputStream(data.getData())) {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            final byte[] bytes = bos.toByteArray();
            if (bytes.length > 8 * 1024 * 1024) { toast("图片太大，请选 8 MB 以内"); return; }
            android.graphics.Bitmap bmp =
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bmp != null && createAvatar != null) {
                createAvatar.setImageBitmap(Avatar.circle(bmp));
            }
            Api.upload("avatar.png", "image/png", bytes, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    createAvatarPath = "/api/files/" + d.optString("id");
                    toast("头像已上传");
                }
                @Override public void err(String c, String m) { toast(m); }
            });
        } catch (Exception e) {
            toast("读取图片失败");
        }
    }

    private void sendNotice() {
        final EditText title = new EditText(this);
        title.setHint("标题，例如：版本更新");
        final EditText body = new EditText(this);
        body.setHint("内容");
        body.setMinLines(3);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);
        box.addView(title);
        box.addView(body);

        new AlertDialog.Builder(this)
                .setTitle("发布通知")
                .setMessage("所有用户下次进入 App 时会看到")
                .setView(box)
                .setPositiveButton("发布", (d, w) -> Api.adminNotice(
                        title.getText().toString().trim(),
                        body.getText().toString().trim(), new Api.Cb() {
                            @Override public void ok(JSONObject r) { toast("已发布"); }
                            @Override public void err(String c, String m) { toast(m); }
                        }))
                .setNegativeButton("取消", null)
                .show();
    }

    private void banDialog(int target, String name) {
        final EditText reason = new EditText(this);
        reason.setHint("封禁原因");
        final EditText days = new EditText(this);
        days.setHint("封禁天数（0 表示永久）");
        days.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);
        box.addView(reason);
        box.addView(days);

        new AlertDialog.Builder(this)
                .setTitle("封禁 " + name)
                .setView(box)
                .setPositiveButton("确定", (d, w) -> {
                    final int n;
                    int tmp = 0;
                    try { tmp = Integer.parseInt(days.getText().toString().trim()); } catch (Exception ignored) {}
                    n = tmp;
                    Api.adminBan(target, "ban", reason.getText().toString().trim(), n, new Api.Cb() {
                        @Override public void ok(JSONObject x) {
                            toast(n > 0 ? ("已封禁 " + n + " 天") : "已永久封禁");
                            selectTab(0);
                        }
                        @Override public void err(String c, String m) { toast(m); }
                    });
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void muteDialog(int target, String name) {
        final EditText reason = new EditText(this);
        reason.setHint("禁言原因");
        final EditText minutes = new EditText(this);
        minutes.setHint("禁言分钟数（0 表示永久）");
        minutes.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);
        box.addView(reason);
        box.addView(minutes);

        new AlertDialog.Builder(this)
                .setTitle("禁言 " + name)
                .setView(box)
                .setPositiveButton("确定", (d, w) -> {
                    final int n;
                    int tmp = 0;
                    try { tmp = Integer.parseInt(minutes.getText().toString().trim()); } catch (Exception ignored) {}
                    n = tmp;
                    Api.adminMute(target, reason.getText().toString().trim(), n, new Api.Cb() {
                        @Override public void ok(JSONObject x) {
                            toast(n > 0 ? ("已禁言 " + n + " 分钟") : "已永久禁言");
                            selectTab(0);
                        }
                        @Override public void err(String c, String m) { toast(m); }
                    });
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void buildChats(String type) {
        LinearLayout box = card("群聊".equals(typeName(type)) ? "群聊会话" : "私聊会话");
        content.addView(box);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        box.addView(list);
        loadChatList(list, type);
    }

    private String typeName(String t) { return "group".equals(t) ? "群聊" : "私聊"; }

    private void loadChatList(LinearLayout box, String type) {
        box.removeAllViews();
        box.addView(small("加载中…"));
        Api.adminChats(type, new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                box.removeAllViews();
                if (a.length() == 0) { box.addView(small("暂无会话")); return; }
                for (int i = 0; i < a.length(); i++) {
                    JSONObject c = a.optJSONObject(i);
                    if (c != null) box.addView(chatRow(c));
                }
            }
            @Override public void err(String c, String m) { box.removeAllViews(); box.addView(small(m)); }
        });
    }

    private View chatRow(JSONObject c) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(8), 0, dp(10));

        TextView t = new TextView(this);
        boolean group = "group".equals(c.optString("type"));
        t.setText((group ? "[群] " : "[私] ") + "#" + c.optInt("id") + " " + c.optString("title"));
        t.setTextSize(13);
        t.setTextColor(0xFF101114);
        row.addView(t);

        TextView meta = new TextView(this);
        JSONObject last = c.optJSONObject("last");
        String preview = previewOf(last);
        meta.setText(c.optInt("member_count") + " 人 · " + c.optInt("message_count")
                + " 条" + (preview.isEmpty() ? "" : " · " + preview));
        meta.setTextSize(11.5f);
        meta.setTextColor(0xFF7C838D);
        row.addView(meta);

        row.setOnClickListener(v -> AdminChatActivity.open(this, c.optInt("id"), c.optString("title"), false));
        return row;
    }

    private String previewOf(JSONObject last) {
        if (last == null) return "";
        String lt = last.optString("type");
        String s = "text".equals(lt) ? last.optString("content")
                : "image".equals(lt) ? "[图片]"
                : "sticker".equals(lt) ? "[表情]"
                : "file".equals(lt) ? "[文件] " + last.optString("content")
                : "recalled".equals(lt) ? "[已撤回]" : "";
        s = s.replace("\n", " ");
        return s.length() > 26 ? s.substring(0, 26) + "…" : s;
    }

    /** 打开会话消息；asService=true 时可以以服务号身份回复 */
    private void openChat(int chatId, String title, boolean asService) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(12), dp(12), dp(12));
        ScrollView sv = new ScrollView(this);
        sv.addView(box);

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("#" + chatId + " " + title)
                .setView(sv)
                .setPositiveButton("关闭", null);

        AlertDialog dlg = b.create();
        dlg.show();

        loadMessages(box, chatId);

        if (asService) {
            LinearLayout replyRow = new LinearLayout(this);
            replyRow.setOrientation(LinearLayout.HORIZONTAL);
            final EditText et = new EditText(this);
            et.setHint("以 TiuTiu服务 身份回复…");
            et.setTextSize(13);
            replyRow.addView(et, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button send = tiny("发送", 0xFF0A84FF);
            send.setOnClickListener(v -> {
                String text = et.getText().toString().trim();
                if (text.isEmpty()) return;
                Api.adminServiceReply(chatId, text, new Api.Cb() {
                    @Override public void ok(JSONObject d) {
                        et.setText("");
                        toast("已发送");
                        loadMessages(box, chatId);
                    }
                    @Override public void err(String c, String m) { toast(m); }
                });
            });
            replyRow.addView(send);
            box.addView(replyRow);
        }
    }

    private void loadMessages(LinearLayout box, int chatId) {
        Api.adminChatMessages(chatId, new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                // 保留回复栏（最后 1 个子 View 可能是回复行）
                View replyRow = null;
                if (box.getChildCount() > 0) {
                    View lastV = box.getChildAt(box.getChildCount() - 1);
                    if (lastV instanceof LinearLayout
                            && ((LinearLayout) lastV).getChildCount() == 2
                            && ((LinearLayout) lastV).getChildAt(0) instanceof EditText) {
                        replyRow = lastV;
                    }
                }
                box.removeAllViews();
                if (a.length() == 0) box.addView(small("没有消息"));
                for (int i = 0; i < a.length(); i++) {
                    JSONObject m = a.optJSONObject(i);
                    if (m != null) box.addView(msgRow(m));
                }
                if (replyRow != null) box.addView(replyRow);
            }
            @Override public void err(String c, String m) { box.addView(small(m)); }
        });
    }

    private View msgRow(JSONObject m) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(5), 0, dp(5));

        TextView t = new TextView(this);
        String type = m.optString("type");
        String content = m.optString("content");
        String label = "text".equals(type) ? content
                : "image".equals(type) ? "[图片]"
                : "sticker".equals(type) ? "[表情]"
                : "file".equals(type) ? "[文件] " + content
                : "recalled".equals(type) ? "[已撤回] " + content
                : "system".equals(type) ? "[系统] " + content : "[消息]";
        t.setText("#" + m.optInt("id") + "  uid" + m.optInt("sender_id") + "  " + label);
        t.setTextSize(11.5f);
        t.setTextColor("recalled".equals(type) ? 0xFF7C838D : 0xFF101114);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(t);

        if (!"recalled".equals(type)) {
            Button b = tiny("撤回", 0xFFD93025);
            b.setOnClickListener(v -> Api.adminRecall(m.optInt("id"),
                    "该消息审核不通过，已被管理员撤回", new Api.Cb() {
                        @Override public void ok(JSONObject d) {
                            toast("已撤回 #" + m.optInt("id"));
                            t.setTextColor(0xFF7C838D);
                        }
                        @Override public void err(String c, String mm) { toast(mm); }
                    }));
            row.addView(b);
        }
        return row;
    }

    // ------------------------------------------------------------ 举报
    private void buildReports() {
        LinearLayout box = card("举报待审");
        content.addView(box);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        box.addView(list);
        Button refresh = ghost(box, "刷新");
        refresh.setOnClickListener(v -> loadReports(list));
        loadReports(list);
    }

    private void loadReports(LinearLayout box) {
        box.removeAllViews();
        box.addView(small("加载中…"));
        Api.adminReports(new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                box.removeAllViews();
                if (a.length() == 0) { box.addView(small("没有待处理的举报")); return; }
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o != null) box.addView(reportRow(o));
                }
            }
            @Override public void err(String c, String m) { box.removeAllViews(); box.addView(small(m)); }
        });
    }

    private View reportRow(JSONObject r) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(6), 0, dp(8));

        TextView head = new TextView(this);
        head.setText("举报人 " + r.optString("reporter") + " · " + r.optString("reason")
                + "\n消息 #" + r.optInt("msg_id") + " · 会话 " + r.optInt("chat_id"));
        head.setTextSize(12.5f);
        head.setTextColor(0xFF101114);
        wrap.addView(head);

        TextView body = new TextView(this);
        String c = r.optString("content");
        body.setText("内容：" + (c.isEmpty() ? "(无文字)" : c));
        body.setTextSize(12);
        body.setTextColor(0xFF7C838D);
        wrap.addView(body);

        LinearLayout btns = new LinearLayout(this);
        Button recall = tiny("撤回并处理", 0xFFD93025);
        recall.setOnClickListener(v -> Api.adminResolveReport(r.optInt("id"), "recall", new Api.Cb() {
            @Override public void ok(JSONObject d) { toast("已撤回"); selectTab(3); }
            @Override public void err(String cc, String mm) { toast(mm); }
        }));
        Button ignore = tiny("忽略", 0xFF7C838D);
        ignore.setOnClickListener(v -> Api.adminResolveReport(r.optInt("id"), "ignore", new Api.Cb() {
            @Override public void ok(JSONObject d) { toast("已忽略"); selectTab(3); }
            @Override public void err(String cc, String mm) { toast(mm); }
        }));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        lp.setMargins(0, dp(4), dp(8), 0);
        btns.addView(recall, lp);
        btns.addView(ignore, new LinearLayout.LayoutParams(0, dp(36), 1f));
        wrap.addView(btns);
        return wrap;
    }

    // ------------------------------------------------------------ 服务
    private void buildService() {
        LinearLayout intro = card("TiuTiu服务");
        content.addView(intro);
        intro.addView(small("官方服务号：注册/登录通知、自动回复、客服咨询都走这里。\n"
                + "下面列出所有和它对话过的用户，可以直接以服务号身份回复。"));

        final EditText bc = new EditText(this);
        bc.setHint("广播内容（发给所有用户）");
        bc.setTextSize(13);
        intro.addView(bc);
        Button bb = primary(intro, "发送广播");
        bb.setOnClickListener(v -> {
            String text = bc.getText().toString().trim();
            if (text.isEmpty()) return;
            bb.setEnabled(false);
            Api.adminBroadcast(text, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    bb.setEnabled(true);
                    bc.setText("");
                    toast("已发送给 " + d.optInt("sent") + " 个用户");
                }
                @Override public void err(String c, String m) { bb.setEnabled(true); toast(m); }
            });
        });

        LinearLayout box = card("咨询会话");
        content.addView(box);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        box.addView(list);
        loadServiceChats(list);
    }

    private void loadServiceChats(LinearLayout box) {
        box.removeAllViews();
        box.addView(small("加载中…"));
        Api.adminServiceChats(new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                box.removeAllViews();
                if (a.length() == 0) { box.addView(small("还没有用户咨询")); return; }
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o != null) box.addView(serviceRow(o));
                }
            }
            @Override public void err(String c, String m) { box.removeAllViews(); box.addView(small(m)); }
        });
    }

    private View serviceRow(JSONObject o) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(8), 0, dp(10));

        JSONObject u = o.optJSONObject("user");
        TextView t = new TextView(this);
        String name = u == null ? "未知用户" : u.optString("nickname")
                + " #" + u.optString("no");
        t.setText(name + "  ·  " + o.optInt("message_count") + " 条");
        t.setTextSize(13);
        t.setTextColor(0xFF101114);
        row.addView(t);

        TextView meta = new TextView(this);
        meta.setText(previewOf(o.optJSONObject("last")));
        meta.setTextSize(11.5f);
        meta.setTextColor(0xFF7C838D);
        row.addView(meta);

        final int chatId = o.optInt("chat_id");
        row.setOnClickListener(v -> AdminChatActivity.open(this, chatId, name, true));
        return row;
    }

    // ------------------------------------------------------------ 控件
    private LinearLayout card(String title) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.WHITE);
        box.setPadding(dp(14), dp(12), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        box.setLayoutParams(lp);

        if (title != null && !title.isEmpty()) {
            TextView t = new TextView(this);
            t.setText(title);
            t.setTextSize(14);
            t.setTypeface(null, 1);
            t.setTextColor(0xFF101114);
            t.setPadding(0, 0, 0, dp(8));
            box.addView(t);
        }
        return box;
    }

    private EditText field(LinearLayout parent, String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setTextSize(14);
        et.setSingleLine(true);
        et.setBackgroundColor(0xFFF2F3F5);
        et.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(8));
        parent.addView(et, lp);
        return et;
    }

    private static final int REQ_AVATAR = 4001;

    private void pickAvatar(android.widget.ImageView view) {
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        startActivityForResult(android.content.Intent.createChooser(i, "选择头像"), REQ_AVATAR);
    }

    @Override protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_CREATE_AVATAR) {
            handleCreateAvatar(res, data);
            return;
        }
        if (req != REQ_AVATAR || res != RESULT_OK || data == null || data.getData() == null) return;
        try (java.io.InputStream is = getContentResolver().openInputStream(data.getData())) {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            final byte[] bytes = bos.toByteArray();

            Api.upload("avatar.png", "image/png", bytes, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    JSONObject patch = new JSONObject();
                    try {
                        patch.put("avatar", "/api/files/" + d.optString("id"));
                        patch.put("profile_done", 1);
                    } catch (Exception ignored) {}
                    Api.updateMe(patch, new Api.Cb() {
                        @Override public void ok(JSONObject me) {
                            Api.me = me;
                            Api.save(AdminPanelActivity.this);
                            toast("头像已更新");
                            recreate();
                        }
                        @Override public void err(String c, String m) { toast(m); }
                    });
                }
                @Override public void err(String c, String m) { toast(m); }
            });
        } catch (Exception e) {
            toast("读取图片失败");
        }
    }

    private Button primary(LinearLayout parent, String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(0xFF0A84FF);
        parent.addView(b, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        return b;
    }

    private Button ghost(LinearLayout parent, String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(0xFF101114);
        b.setBackgroundColor(0xFFEDEFF3);
        parent.addView(b, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        return b;
    }

    private Button tiny(String text, int bg, int fg) {
        Button b = tiny(text, bg);
        b.setTextColor(fg);
        return b;
    }

    private Button tiny(String text, int color) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(11.5f);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(color);
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)));
        return b;
    }

    private TextView small(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(12);
        t.setTextColor(0xFF7C838D);
        t.setPadding(0, dp(3), 0, dp(3));
        return t;
    }

    private int dp(int v) { return Math.round(getResources().getDisplayMetrics().density * v); }

    private void toast(String m) {
        ui.post(() -> Toast.makeText(this, m, Toast.LENGTH_SHORT).show());
    }
}
