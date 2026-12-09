package org.natity.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 群信息：成员列表 / 转让群主 / 退群 */
public class GroupInfoActivity extends Activity {

    private int chatId;
    private LinearLayout list;
    private JSONObject chat;
    private boolean isOwner;

    public static final String EXTRA_CHAT_ID = "chat_id";

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        chatId = getIntent().getIntExtra(EXTRA_CHAT_ID, 0);

        LinearLayout root = UiKit.v(this);
        root.setBackgroundColor(0xFF0E1013);

        LinearLayout bar = UiKit.h(this);
        bar.setBackgroundColor(0xFF12151A);
        UiKit.pad(bar, this, 12, 0, 12, 0);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52)));
        android.widget.ImageView back = UiKit.icon(this, R.drawable.ic_back, 22, 0xFFE8EAED);
        back.setOnClickListener(v -> finish());
        bar.addView(back);
        TextView title = UiKit.text(this, "群信息", 16, 0xFFE8EAED, true);
        UiKit.pad(title, this, 12, 0, 0, 0);
        bar.addView(title);
        root.addView(bar);

        ScrollView scroll = new ScrollView(this);
        list = UiKit.v(this);
        list.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 24));
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        load();
    }

    private void load() {
        Api.chatDetail(chatId, new Api.Cb() {
            @Override public void ok(JSONObject d) {
                chat = d;
                isOwner = d.optInt("owner_id") == Api.myId();
                render();
            }
            @Override public void err(String c, String m) { Ui.toast(GroupInfoActivity.this, m); }
        });
    }

    private void render() {
        list.removeAllViews();
        if (chat == null) return;

        TextView title = UiKit.text(this, chat.optString("title"), 18, 0xFFE8EAED, true);
        title.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 4));
        list.addView(title);

        int count = 0;
        JSONArray ms = chat.optJSONArray("members");
        if (ms != null) count = ms.length();
        TextView sub = UiKit.text(this, count + " 位成员", 12.5f, 0xFF8A9099, false);
        sub.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 12));
        list.addView(sub);

        if (ms != null) {
            for (int i = 0; i < ms.length(); i++) {
                JSONObject m = ms.optJSONObject(i);
                if (m != null) list.addView(memberRow(m));
            }
        }

        list.addView(UiKit.space(this, 20));

        if (isOwner) {
            TextView transfer = UiKit.text(this, "转让群主", 15, 0xFF0A84FF, false);
            transfer.setGravity(Gravity.CENTER);
            transfer.setBackgroundColor(0xFF14171C);
            transfer.setPadding(0, Ui.dp(this, 15), 0, Ui.dp(this, 15));
            transfer.setOnClickListener(v -> pickNewOwner());
            list.addView(transfer, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        TextView leave = UiKit.text(this, "退出群聊", 15, 0xFFD93025, false);
        leave.setGravity(Gravity.CENTER);
        leave.setBackgroundColor(0xFF14171C);
        leave.setPadding(0, Ui.dp(this, 15), 0, Ui.dp(this, 15));
        leave.setOnClickListener(v -> confirmLeave());
        list.addView(leave, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private View memberRow(JSONObject m) {
        LinearLayout row = UiKit.h(this);
        UiKit.pad(row, this, 16, 9, 16, 9);

        android.widget.ImageView av = new android.widget.ImageView(this);
        int size = Ui.dp(this, 40);
        av.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        Avatar.bind(this, av, m.optInt("id"), m.optString("nickname"),
                m.optString("avatar"), 40);
        row.addView(av);

        LinearLayout col = UiKit.v(this);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMargins(Ui.dp(this, 12), 0, 0, 0);
        col.setLayoutParams(clp);

        LinearLayout nameRow = UiKit.h(this);
        nameRow.addView(UiKit.text(this, m.optString("nickname"), 15, 0xFFE8EAED, false));
        String role = m.optString("role", "user");
        if ("admin".equals(role) || "service".equals(role)) {
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.setMargins(Ui.dp(this, 6), 0, 0, 0);
            nameRow.addView(UiKit.officialBadge(this), blp);
        }
        col.addView(nameRow);

        String mno = m.optString("no", m.optString("number", ""));
        if (mno.startsWith("S")) mno = mno.substring(1);
        TextView handle = UiKit.text(this, "TiuTiu号 " + mno, 11.5f, 0xFF6E757F, false);
        handle.setPadding(0, Ui.dp(this, 2), 0, 0);
        col.addView(handle);
        row.addView(col);

        if (chat != null && m.optInt("id") == chat.optInt("owner_id")) {
            TextView owner = UiKit.text(this, "群主", 11, 0xFFE8A33D, false);
            row.addView(owner);
        }
        return row;
    }

    private void pickNewOwner() {
        JSONArray ms = chat.optJSONArray("members");
        if (ms == null) return;
        final java.util.List<JSONObject> cand = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        for (int i = 0; i < ms.length(); i++) {
            JSONObject m = ms.optJSONObject(i);
            if (m == null) continue;
            if (m.optInt("id") == Api.myId()) continue;
            cand.add(m);
            names.add(m.optString("nickname"));
        }
        if (cand.isEmpty()) { Ui.toast(this, "没有其他成员"); return; }

        new AlertDialog.Builder(this)
                .setTitle("选择新群主")
                .setItems(names.toArray(new String[0]), (d, i) -> {
                    int uid = cand.get(i).optInt("id");
                    Api.transferOwner(chatId, uid, new Api.Cb() {
                        @Override public void ok(JSONObject r) {
                            Ui.toast(GroupInfoActivity.this, "已转让");
                            load();
                        }
                        @Override public void err(String c, String m) {
                            Ui.toast(GroupInfoActivity.this, m);
                        }
                    });
                }).show();
    }

    private void confirmLeave() {
        new AlertDialog.Builder(this)
                .setTitle("退出群聊")
                .setMessage(isOwner
                        ? "你是群主，退出后群主会自动转给最早加入的成员。确定退出？"
                        : "确定要退出这个群聊吗？")
                .setPositiveButton("退出", (d, w) -> Api.leaveChat(chatId, new Api.Cb() {
                    @Override public void ok(JSONObject r) {
                        Ui.toast(GroupInfoActivity.this, "已退出");
                        finish();
                    }
                    @Override public void err(String c, String m) {
                        Ui.toast(GroupInfoActivity.this, m);
                    }
                }))
                .setNegativeButton("取消", null)
                .show();
    }
}
