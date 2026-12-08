package org.natity.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 管理端查看某个会话：可上下翻、长按操作、以服务号回复 */
public class AdminChatActivity extends Activity {

    private int chatId;
    private String title;
    private boolean canReply;
    private ListView list;
    private Adapter adapter;
    private EditText input;

    public static void open(Context c, int chatId, String title, boolean canReply) {
        android.content.Intent i = new android.content.Intent(c, AdminChatActivity.class);
        i.putExtra("chat_id", chatId);
        i.putExtra("title", title);
        i.putExtra("can_reply", canReply);
        c.startActivity(i);
    }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        chatId = getIntent().getIntExtra("chat_id", 0);
        title = getIntent().getStringExtra("title");
        canReply = getIntent().getBooleanExtra("can_reply", false);
        if (title == null) title = "会话 " + chatId;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF2F3F5);

        // 顶栏
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(Color.WHITE);
        top.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextSize(26);
        back.setTextColor(0xFF101114);
        back.setPadding(dp(14), 0, dp(14), dp(4));
        back.setOnClickListener(v -> finish());
        top.addView(back);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("#" + chatId + " " + title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(null, 1);
        tvTitle.setTextColor(0xFF101114);
        tvTitle.setSingleLine(true);
        tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(tvTitle);

        TextView tvHint = new TextView(this);
        tvHint.setText("长按消息");
        tvHint.setPadding(0, 0, Ui.dp(this, 8), 0);
        top.addView(tvHint);

        if (!canReply) {
            TextView members = new TextView(this);
            members.setText("成员");
            members.setTextSize(12);
            members.setTextColor(0xFF0A84FF);
            members.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
            members.setOnClickListener(v -> showMembers());
            top.addView(members);
            tvHint.setVisibility(View.GONE);
        }
        tvHint.setVisibility(canReply ? View.VISIBLE : View.GONE);
        tvHint.setTextSize(11);
        tvHint.setTextColor(0xFF7C838D);
        tvHint.setPadding(0, 0, dp(14), 0);
        top.addView(tvHint);
        root.addView(top);

        list = new ListView(this);
        list.setDividerHeight(0);
        list.setBackgroundColor(0xFFF2F3F5);
        adapter = new Adapter();
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        if (canReply) {
            LinearLayout bar = new LinearLayout(this);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setBackgroundColor(Color.WHITE);
            bar.setPadding(dp(10), dp(8), dp(10), dp(8));

            input = new EditText(this);
            input.setHint("以 TiuTiu服务 身份回复…");
            input.setTextSize(14);
            input.setBackgroundColor(0xFFF2F3F5);
            input.setPadding(dp(12), dp(9), dp(12), dp(9));
            bar.addView(input, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView send = new TextView(this);
            send.setText("发送");
            send.setTextSize(13.5f);
            send.setTextColor(Color.WHITE);
            send.setGravity(Gravity.CENTER);
            send.setBackgroundColor(0xFF0A84FF);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(64), dp(40));
            slp.setMargins(dp(8), 0, 0, 0);
            bar.addView(send, slp);
            send.setOnClickListener(v -> sendReply());
            root.addView(bar);
        }

        setContentView(root);
        load();
    }


    private void showMembers() {
        Api.adminChats("", new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                JSONObject target = null;
                for (int i = 0; i < a.length(); i++) {
                    JSONObject c = a.optJSONObject(i);
                    if (c != null && c.optInt("id") == chatId) { target = c; break; }
                }
                if (target == null) { Ui.toast(AdminChatActivity.this, "找不到该会话"); return; }

                LinearLayout box = new LinearLayout(AdminChatActivity.this);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setPadding(dp(12), dp(8), dp(12), 0);

                JSONArray ms = target.optJSONArray("members");
                if (ms == null || ms.length() == 0) {
                    Ui.toast(AdminChatActivity.this, "没有成员");
                    return;
                }
                for (int i = 0; i < ms.length(); i++) {
                    final JSONObject m = ms.optJSONObject(i);
                    if (m == null) continue;
                    LinearLayout row = new LinearLayout(AdminChatActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(0, dp(8), 0, dp(8));

                    TextView name = new TextView(AdminChatActivity.this);
                    name.setText(m.optString("nickname") + "  #" + m.optString("no")
                            + "  @" + m.optString("username"));
                    name.setTextSize(13);
                    name.setTextColor(0xFF101114);
                    row.addView(name, new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    if (!"admin".equals(m.optString("role"))
                            && !"service".equals(m.optString("role"))) {
                        TextView kick = new TextView(AdminChatActivity.this);
                        kick.setText("移出");
                        kick.setTextSize(11.5f);
                        kick.setTextColor(Color.WHITE);
                        kick.setBackgroundColor(0xFFD93025);
                        kick.setPadding(dp(10), dp(6), dp(10), dp(6));
                        kick.setOnClickListener(v -> Api.kickMember(chatId, m.optInt("id"),
                                new Api.Cb() {
                                    @Override public void ok(JSONObject d) {
                                        Ui.toast(AdminChatActivity.this, "已移出");
                                    }
                                    @Override public void err(String c, String mm) {
                                        Ui.toast(AdminChatActivity.this, mm);
                                    }
                                }));
                        row.addView(kick);
                    }
                    box.addView(row);
                }

                new AlertDialog.Builder(AdminChatActivity.this)
                        .setTitle("群成员")
                        .setView(box)
                        .setPositiveButton("关闭", null)
                        .show();
            }
            @Override public void err(String c, String m) { Ui.toast(AdminChatActivity.this, m); }
        });
    }

    private void load() {
        Api.adminChatMessages(chatId, new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                List<JSONObject> rows = new ArrayList<>();
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o != null) rows.add(o);
                }
                adapter.setData(rows);
                list.setSelection(adapter.getCount() - 1);
            }
            @Override public void err(String c, String m) { Ui.toast(AdminChatActivity.this, m); }
        });
    }

    private void sendReply() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");
        Api.adminServiceReply(chatId, text, new Api.Cb() {
            @Override public void ok(JSONObject d) { load(); }
            @Override public void err(String c, String m) { Ui.toast(AdminChatActivity.this, m); }
        });
    }

    private void onLongPress(JSONObject m) {
        final String[] items = {"复制内容", "撤回（审核不通过）", "取消"};
        new AlertDialog.Builder(this)
                .setTitle("消息 #" + m.optInt("id"))
                .setItems(items, (d, which) -> {
                    if (which == 0) {
                        String text = m.optString("content");
                        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(ClipData.newPlainText("msg", text));
                        Ui.toast(this, "已复制");
                    } else if (which == 1) {
                        Api.adminRecall(m.optInt("id"), "该消息审核不通过，已被管理员撤回",
                                new Api.Cb() {
                                    @Override public void ok(JSONObject r) {
                                        Ui.toast(AdminChatActivity.this, "已撤回");
                                        load();
                                    }
                                    @Override public void err(String c, String mm) {
                                        Ui.toast(AdminChatActivity.this, mm);
                                    }
                                });
                    }
                })
                .show();
    }

    // ---------------------------------------------------------------- 列表
    class Adapter extends BaseAdapter {
        private final List<JSONObject> data = new ArrayList<>();

        void setData(List<JSONObject> d) {
            data.clear();
            data.addAll(d);
            notifyDataSetChanged();
        }

        @Override public int getCount() { return data.size(); }
        @Override public Object getItem(int i) { return data.get(i); }
        @Override public long getItemId(int i) { return data.get(i).optInt("id"); }

        @Override public View getView(int i, View reuse, ViewGroup parent) {
            JSONObject m = data.get(i);
            String type = m.optString("type");

            LinearLayout row = new LinearLayout(AdminChatActivity.this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(14), dp(8), dp(14), dp(8));

            TextView head = new TextView(AdminChatActivity.this);
            head.setText("#" + m.optInt("id") + "  " + m.optString("sender_nick")
                    + "  uid" + m.optInt("sender_id"));
            head.setTextSize(11);
            head.setTextColor(0xFF9AA0A8);
            row.addView(head);

            TextView body = new TextView(AdminChatActivity.this);
            String content = m.optString("content");
            String text = "text".equals(type) ? content
                    : "image".equals(type) ? "[图片]"
                    : "sticker".equals(type) ? "[表情]"
                    : "file".equals(type) ? "[文件] " + content
                    : "recalled".equals(type) ? "（已撤回）" + content
                    : "system".equals(type) ? content : "[消息]";
            body.setText(text);
            body.setTextSize(14);
            body.setTextColor("recalled".equals(type) ? 0xFF9AA0A8 : 0xFF101114);
            body.setBackgroundColor("recalled".equals(type) ? 0xFFEDEFF3 : Color.WHITE);
            body.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.addView(body);

            row.setOnLongClickListener(v -> {
                onLongPress(m);
                return true;
            });
            return row;
        }
    }

    private int dp(int v) { return Math.round(getResources().getDisplayMetrics().density * v); }
}
