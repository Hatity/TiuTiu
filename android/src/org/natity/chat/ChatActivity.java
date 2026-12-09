package org.natity.chat;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** 聊天窗口 */
public class ChatActivity extends Activity {

    public static int openedChatId = 0;

    private static final int REQ_IMAGE = 1001;
    private static final int REQ_FILE = 1002;

    private int chatId;
    private String title;
    private boolean isGroup;
    private MsgAdapter adapter;
    private ListView list;
    private EditText input;
    private LinearLayout panel;
    private LinearLayout attach;
    private TextView sendBtn;
    private boolean panelShown = false;
    private LinearLayout noticeBar;
    private TextView noticeText;
    private int chatOwnerId = 0;

    private final Handler poll = new Handler(Looper.getMainLooper());
    private boolean running = true;
    private int lastId = 0;

    private static final String[] EMOJI = {
            "😀", "😄", "😁", "😆", "😅", "😂", "🙂", "😊", "😍", "🥰", "😘", "😜",
            "🤪", "😎", "🤔", "😴", "😭", "😡", "🥺", "😱", "🤗", "🤝", "👍", "👎",
            "👏", "🙏", "💪", "🎉", "❤️", "💔", "🔥", "⭐", "🌙", "☀️", "🍀", "🎁"
    };

    public static void open(Context c, int chatId, String title, boolean isGroup) {
        Intent i = new Intent(c, ChatActivity.class);
        i.putExtra("chat_id", chatId);
        i.putExtra("title", title);
        i.putExtra("is_group", isGroup);
        c.startActivity(i);
    }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        chatId = getIntent().getIntExtra("chat_id", 0);
        openedChatId = chatId;
        Notifier.clear(this, chatId);
        title = getIntent().getStringExtra("title");
        if (title == null) title = "聊天";
        isGroup = getIntent().getBooleanExtra("is_group", false);

        LinearLayout root = UiKit.v(this);
        root.setBackgroundColor(0xFF0E1013);

        // ---------- 顶栏 ----------
        LinearLayout top = UiKit.h(this);
        top.setBackgroundColor(0xFF12151A);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 54)));

        android.widget.ImageView back = UiKit.icon(this, R.drawable.ic_back, 22, 0xFFE8EAED);
        UiKit.pad(back, this, 14, 0, 14, 0);
        back.setOnClickListener(v -> finish());
        top.addView(back);

        LinearLayout titleBox = UiKit.v(this);
        titleBox.setGravity(Gravity.CENTER);
        titleBox.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tvTitle = UiKit.text(this, title, 16.5f, 0xFFE8EAED, true);
        tvTitle.setGravity(Gravity.CENTER);
        titleBox.addView(tvTitle);
        TextView tvSub = UiKit.text(this, "", 11, 0xFF9AA0A8, false);
        tvSub.setGravity(Gravity.CENTER);
        tvSub.setVisibility(View.GONE);
        titleBox.addView(tvSub);
        top.addView(titleBox);

        android.widget.ImageView more = UiKit.icon(this, R.drawable.ic_more, 20, 0xFFE8EAED);
        UiKit.pad(more, this, 14, 0, 14, 0);
        more.setOnClickListener(v -> showChatInfo());
        top.addView(more);

        root.addView(top);
        root.addView(UiKit.divider(this));

        noticeBar = UiKit.h(this);
        noticeBar.setBackgroundColor(0xFF1B2430);
        UiKit.pad(noticeBar, this, 14, 8, 14, 8);
        noticeBar.setVisibility(View.GONE);
        TextView noticeLabel = UiKit.text(this, "群公告", 11, 0xFF0A84FF, true);
        noticeBar.addView(noticeLabel);
        noticeText = UiKit.text(this, "", 12.5f, 0xFFB6BCC6, false);
        noticeText.setPadding(Ui.dp(this, 8), 0, 0, 0);
        noticeText.setMaxLines(1);
        noticeText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        noticeBar.addView(noticeText, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView arrow = UiKit.text(this, "⌄", 12, 0xFF0A84FF, false);
        arrow.setPadding(Ui.dp(this, 6), 0, 0, 0);
        noticeBar.addView(arrow);
        noticeBar.setOnClickListener(v -> {
            boolean expanded = noticeText.getMaxLines() > 1;
            noticeText.setMaxLines(expanded ? 1 : 6);
            noticeText.setEllipsize(expanded
                    ? android.text.TextUtils.TruncateAt.END : null);
            arrow.setText(expanded ? "⌄" : "⌃");
        });
        root.addView(noticeBar);

        list = new ListView(this);
        list.setDividerHeight(0);
        list.setBackgroundColor(0xFF0E1013);
        list.setTranscriptMode(ListView.TRANSCRIPT_MODE_NORMAL);
        adapter = new MsgAdapter(this);
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        panel = UiKit.v(this);
        panel.setBackgroundColor(0xFF12151A);
        panel.setVisibility(View.GONE);
        root.addView(panel);

        attach = UiKit.h(this);
        attach.setBackgroundColor(0xFF12151A);
        attach.setVisibility(View.GONE);
        UiKit.pad(attach, this, 14, 10, 14, 10);
        root.addView(attach);

        root.addView(UiKit.divider(this));
        root.addView(buildInputBar());
        setContentView(root);

        adapter.setOnMsgLongClick(this::showMsgMenu);

        loadInitial();
        Api.chatDetail(chatId, new Api.Cb() {
            @Override public void ok(org.json.JSONObject d) {
                Models.Chat c = Models.Chat.parse(d);
                adapter.setNames(c.members);
                chatOwnerId = c.ownerId;
                showNotice(c.notice);
            }
            @Override public void err(String code, String msg) { }
        });
    }

    private LinearLayout buildInputBar() {
        LinearLayout bar = UiKit.h(this);
        bar.setBackgroundColor(0xFF12151A);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        UiKit.pad(bar, this, 8, 8, 8, 8);

        // 输入胶囊
        LinearLayout pill = UiKit.h(this);
        pill.setBackground(Ui.round(0xFF1F232A, Ui.dp(this, 20)));
        pill.setGravity(Gravity.CENTER_VERTICAL);
        UiKit.pad(pill, this, 6, 2, 6, 2);

        input = new EditText(this);
        input.setHint("说点什么…");
        input.setTextSize(15);
        input.setTextColor(0xFFE8EAED);
        input.setHintTextColor(0xFF6E757F);
        input.setBackgroundColor(Color.TRANSPARENT);
        UiKit.pad(input, this, 12, 8, 6, 8);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMaxLines(4);
        pill.addView(input, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        android.widget.ImageView sendIv = UiKit.icon(this, R.drawable.ic_send, 18, 0xFFFFFFFF);
        sendIv.setBackground(Ui.round(0xFF0A84FF, Ui.dp(this, 16)));
        sendIv.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                Ui.dp(this, 32), Ui.dp(this, 32));
        slp.setMargins(0, 0, Ui.dp(this, 3), 0);
        pill.addView(sendIv, slp);
        sendIv.setOnClickListener(v -> sendText());

        bar.addView(pill, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // 表情
        android.widget.ImageView emojiBtn = UiKit.icon(this, R.drawable.ic_emoji, 24, 0xFFB6BCC6);
        UiKit.pad(emojiBtn, this, 10, 0, 8, 0);
        emojiBtn.setOnClickListener(v -> togglePanel());
        bar.addView(emojiBtn);

        // 附件
        android.widget.ImageView plus = UiKit.icon(this, R.drawable.ic_attach, 22, 0xFFB6BCC6);
        UiKit.pad(plus, this, 6, 0, 6, 0);
        plus.setOnClickListener(v -> toggleAttach());
        bar.addView(plus);

        return bar;
    }

    private void toggleAttach() {
        boolean show = attach.getVisibility() != View.VISIBLE;
        attach.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) return;
        attach.removeAllViews();

        attach.addView(attachItem("相册", () -> { attach.setVisibility(View.GONE); pickImage(); }));
        attach.addView(attachItem("文件", () -> { attach.setVisibility(View.GONE); pickFile(); }));
        if (panel.getVisibility() == View.VISIBLE) { panel.setVisibility(View.GONE); panelShown = false; }
    }

    private View attachItem(String label, Runnable action) {
        LinearLayout item = UiKit.v(this);
        item.setGravity(Gravity.CENTER);
        TextView ico = UiKit.text(this,
                "相册".equals(label) ? "▣" : "▤", 22, 0xFF0A84FF, false);
        ico.setGravity(Gravity.CENTER);
        item.addView(ico);
        TextView tv = UiKit.small(this, label);
        tv.setGravity(Gravity.CENTER);
        item.addView(tv);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        item.setLayoutParams(lp);
        item.setOnClickListener(v -> action.run());
        return item;
    }

    private void showChatInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append("会话：").append(title).append("\n");
        sb.append("类型：").append(isGroup ? "群聊" : "单聊").append("\n");
        int count = adapter.getCount();
        sb.append("本机已加载 ").append(count).append(" 条消息\n");
        sb.append("\n提示：长按消息暂不支持复制，可先截图保存。");
        android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(this)
                .setTitle("聊天信息")
                .setMessage(sb.toString());
        boolean canEdit = isGroup && (Api.isAdmin() || chatOwnerId == Api.myId());
        if (canEdit) {
            b.setNeutralButton("编辑群公告", (d, w) -> editNotice());
        }
        if (isGroup) {
            b.setNegativeButton("群信息", (d, w) -> {
                android.content.Intent i = new android.content.Intent(this, GroupInfoActivity.class);
                i.putExtra(GroupInfoActivity.EXTRA_CHAT_ID, chatId);
                startActivity(i);
            });
        }
        b.setPositiveButton("知道了", null).show();
    }


    // ------------------------------------------------------------ 长按菜单
    private void showMsgMenu(Models.Msg m) {
        boolean mine = m.senderId == Api.myId();
        boolean recalled = "recalled".equals(m.type);
        if (recalled) {
            Ui.toast(this, "该消息已撤回");
            return;
        }

        java.util.List<String> items = new java.util.ArrayList<>();
        java.util.List<Integer> codes = new java.util.ArrayList<>();

        items.add("复制"); codes.add(1);
        items.add("转发"); codes.add(2);
        items.add("收藏"); codes.add(3);
        items.add("删除"); codes.add(4);
        if (mine && System.currentTimeMillis() / 1000 - m.createdAt <= 120) {
            items.add("撤回"); codes.add(5);
        }
        if (!mine) {
            items.add("举报"); codes.add(7);
        }
        if (Api.isAdmin()) {
            items.add("管理员撤回（审核不通过）"); codes.add(6);
        }

        new android.app.AlertDialog.Builder(this)
                .setTitle(m.type.equals("text") ? preview(m.content) : typeName(m.type))
                .setItems(items.toArray(new String[0]), (dlg, which) -> {
                    switch (codes.get(which)) {
                        case 1: doCopy(m); break;
                        case 2: doForward(m); break;
                        case 3: doFavorite(m); break;
                        case 4: adapter.remove(m); Ui.toast(this, "已删除（仅本机）"); break;
                        case 5: doRecall(m); break;
                        case 6: doAdminRecall(m); break;
                        case 7: doReport(m); break;
                    }
                })
                .show();
    }

    private String preview(String s) {
        if (s == null) return "";
        return s.length() > 16 ? s.substring(0, 16) + "…" : s;
    }

    private String typeName(String t) {
        if ("image".equals(t)) return "[图片]";
        if ("sticker".equals(t)) return "[表情]";
        if ("file".equals(t)) return "[文件]";
        return "[消息]";
    }

    private void doCopy(Models.Msg m) {
        String text = "text".equals(m.type) ? m.content
                : Api.fileUrl(m.fileId);
        android.content.ClipboardManager cm =
                (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(android.content.ClipData.newPlainText("TiuTiu", text));
        Ui.toast(this, "已复制");
    }

    private void doFavorite(Models.Msg m) {
        Api.favoriteAdd(m.id, new Api.Cb() {
            @Override public void ok(JSONObject d) { Ui.toast(ChatActivity.this, "已收藏"); }
            @Override public void err(String code, String msg) { Ui.toast(ChatActivity.this, msg); }
        });
    }

    private void doRecall(Models.Msg m) {
        Api.recall(m.id, new Api.Cb() {
            @Override public void ok(JSONObject d) {
                adapter.markRecalled(m, "你撤回了一条消息");
                Ui.toast(ChatActivity.this, "已撤回");
            }
            @Override public void err(String code, String msg) { Ui.toast(ChatActivity.this, msg); }
        });
    }

    private void doAdminRecall(Models.Msg m) {
        Api.adminRecall(m.id, "该消息审核不通过，已被管理员撤回", new Api.Cb() {
            @Override public void ok(JSONObject d) {
                adapter.markRecalled(m, "该消息审核不通过，已被管理员撤回");
                Ui.toast(ChatActivity.this, "已按审核不通过撤回");
            }
            @Override public void err(String code, String msg) { Ui.toast(ChatActivity.this, msg); }
        });
    }


    private void doReport(Models.Msg m) {
        final String[] reasons = {"垃圾广告", "色情低俗", "辱骂攻击", "违法违规", "其他"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("举报这条消息")
                .setItems(reasons, (dlg, which) -> {
                    Api.report(m.id, reasons[which], new Api.Cb() {
                        @Override public void ok(JSONObject d) {
                            Ui.toast(ChatActivity.this, "已举报，管理员会尽快处理");
                        }
                        @Override public void err(String code, String msg) {
                            Ui.toast(ChatActivity.this, msg);
                        }
                    });
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void doForward(Models.Msg m) {
        Api.chats(new Api.ArrCb() {
            @Override public void ok(org.json.JSONArray a) {
                java.util.List<Models.Chat> chats = Models.Chat.parseList(a);
                if (chats.isEmpty()) { Ui.toast(ChatActivity.this, "没有可转发的会话"); return; }
                String[] names = new String[chats.size()];
                for (int i = 0; i < chats.size(); i++) names[i] = chats.get(i).title;

                new android.app.AlertDialog.Builder(ChatActivity.this)
                        .setTitle("转发到")
                        .setItems(names, (dlg, which) -> {
                            Models.Chat target = chats.get(which);
                            Api.send(target.id, m.type, m.content, m.fileId, new Api.Cb() {
                                @Override public void ok(JSONObject d) {
                                    Ui.toast(ChatActivity.this, "已转发到「" + target.title + "」");
                                }
                                @Override public void err(String code, String msg) {
                                    Ui.toast(ChatActivity.this, msg);
                                }
                            });
                        })
                        .show();
            }
            @Override public void err(String code, String msg) { Ui.toast(ChatActivity.this, msg); }
        });
    }

    private void showNotice(String text) {
        if (noticeBar == null) return;
        if (text == null || text.trim().isEmpty()) {
            noticeBar.setVisibility(View.GONE);
        } else {
            noticeText.setText(text.trim());
            noticeBar.setVisibility(View.VISIBLE);
        }
    }

    private void editNotice() {
        final EditText et = new EditText(this);
        et.setText(noticeText.getText().toString());
        et.setHint("输入群公告");
        et.setMinLines(3);
        new android.app.AlertDialog.Builder(this)
                .setTitle("群公告")
                .setView(et)
                .setPositiveButton("保存", (d, w) -> {
                    String text = et.getText().toString().trim();
                    Api.setNotice(chatId, text, new Api.Cb() {
                        @Override public void ok(JSONObject r) {
                            showNotice(text);
                            Ui.toast(ChatActivity.this, "公告已更新");
                        }
                        @Override public void err(String code, String msg) {
                            Ui.toast(ChatActivity.this, msg);
                        }
                    });
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ------------------------------------------------------------ 消息
    private void loadInitial() {
        Api.messages(chatId, 0, new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                List<Models.Msg> msgs = Models.Msg.parseList(a);
                lastId = msgs.isEmpty() ? 0 : msgs.get(msgs.size() - 1).id;
                adapter.setData(msgs);
                scrollBottom();
            }
            @Override public void err(String c, String m) { Ui.toast(ChatActivity.this, m); }
        });
    }

    private void pollNew() {
        if (!running) return;
        Api.messages(chatId, lastId, new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                List<Models.Msg> msgs = Models.Msg.parseList(a);
                if (!msgs.isEmpty()) {
                    lastId = msgs.get(msgs.size() - 1).id;
                    adapter.append(msgs);
                    scrollBottom();
                    // 提示音交由系统通知统一播放
                }
            }
            @Override public void err(String c, String m) {}
        });
        poll.postDelayed(this::pollNew, 2000);
    }

    private void scrollBottom() {
        list.post(() -> list.setSelection(adapter.getCount() - 1));
    }

    private void sendText() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");
        // 发送不再播放声音
        Api.send(chatId, "text", text, "", new Api.Cb() {
            @Override public void ok(JSONObject d) {
                Models.Msg m = Models.Msg.parse(d);
                lastId = Math.max(lastId, m.id);
                adapter.append(java.util.Collections.singletonList(m));
                scrollBottom();
            }
            @Override public void err(String c, String m) { Ui.toast(ChatActivity.this, m); }
        });
    }

    // ------------------------------------------------------------ 表情面板
    private void togglePanel() {
        panelShown = !panelShown;
        if (!panelShown) { panel.setVisibility(View.GONE); return; }
        panel.removeAllViews();
        panel.setVisibility(View.VISIBLE);

        LinearLayout tabs = UiKit.h(this);
        TextView emojiTab = UiKit.text(this, "emoji", 13, UiKit.ACCENT, true);
        UiKit.pad(emojiTab, this, 14, 8, 14, 8);
        TextView stickerTab = UiKit.text(this, "表情包", 13, UiKit.SUB, false);
        UiKit.pad(stickerTab, this, 14, 8, 14, 8);
        tabs.addView(emojiTab);
        tabs.addView(stickerTab);
        panel.addView(tabs);

        LinearLayout body = UiKit.v(this);
        body.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 210)));
        panel.addView(body);

        emojiTab.setOnClickListener(v -> {
            emojiTab.setTextColor(UiKit.ACCENT);
            stickerTab.setTextColor(UiKit.SUB);
            body.removeAllViews();
            body.addView(emojiGrid());
        });
        stickerTab.setOnClickListener(v -> {
            stickerTab.setTextColor(UiKit.ACCENT);
            emojiTab.setTextColor(UiKit.SUB);
            body.removeAllViews();
            body.addView(stickerGrid());
        });
        body.addView(emojiGrid());
    }

    private GridView emojiGrid() {
        GridView g = new GridView(this);
        g.setNumColumns(8);
        g.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return EMOJI.length; }
            @Override public Object getItem(int i) { return EMOJI[i]; }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View v, ViewGroup p) {
                TextView t = UiKit.text(ChatActivity.this, EMOJI[i], 24, UiKit.TEXT, false);
                t.setGravity(Gravity.CENTER);
                t.setLayoutParams(new GridView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ChatActivity.this, 46)));
                return t;
            }
        });
        g.setOnItemClickListener((p, v, pos, id) -> {
            int start = input.getSelectionStart();
            input.getText().insert(start, EMOJI[pos]);
        });
        return g;
    }

    private GridView stickerGrid() {
        GridView g = new GridView(this);
        g.setNumColumns(4);
        g.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return Stickers.names(this_getContext()).size(); }
            @Override public Object getItem(int i) { return Stickers.names(this_getContext()).get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View v, ViewGroup p) {
                android.widget.ImageView iv = new android.widget.ImageView(this_getContext());
                iv.setLayoutParams(new GridView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this_getContext(), 78)));
                iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                iv.setImageBitmap(Stickers.bitmap(this_getContext(),
                        Stickers.names(this_getContext()).get(i)));
                return iv;
            }
        });
        g.setOnItemClickListener((p, v, pos, id) ->
                Stickers.send(this, Stickers.names(this_getContext()).get(pos), chatId,
                        (msg) -> {
                            adapter.append(java.util.Collections.singletonList(msg));
                            lastId = Math.max(lastId, msg.id);
                            scrollBottom();
                        }));
        return g;
    }

    private Context this_getContext() { return this; }

    // ------------------------------------------------------------ 选图 / 选文件
    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(i, "选择图片"), REQ_IMAGE);
    }

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(i, "选择文件"), REQ_FILE);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        String name = queryName(uri, req == REQ_IMAGE ? "image.png" : "file");
        byte[] bytes = readBytes(uri);
        if (bytes == null || bytes.length == 0) { Ui.toast(this, "读取失败"); return; }
        Ui.toast(this, "上传中… " + Ui.size(bytes.length));
        Api.upload(name, Ui.mimeOf(name), bytes, new Api.Cb() {
            @Override public void ok(JSONObject d) {
                String fid = d.optString("id");
                String fname = d.optString("name", name);
                String type = req == REQ_IMAGE ? "image" : "file";
                String content = req == REQ_IMAGE ? "" : fname;
                Api.send(chatId, type, content, fid, new Api.Cb() {
                    @Override public void ok(JSONObject m) {
                        Models.Msg msg = Models.Msg.parse(m);
                        lastId = Math.max(lastId, msg.id);
                        adapter.append(java.util.Collections.singletonList(msg));
                        scrollBottom();
                    }
                    @Override public void err(String c, String m) { Ui.toast(ChatActivity.this, m); }
                });
            }
            @Override public void err(String c, String m) { Ui.toast(ChatActivity.this, m); }
        });
    }

    private String queryName(Uri uri, String fallback) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String s = c.getString(idx);
                    if (s != null && !s.isEmpty()) return s;
                }
            }
        } catch (Exception ignored) {}
        String p = uri.getLastPathSegment();
        return p == null ? fallback : p;
    }

    private byte[] readBytes(Uri uri) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) return null;
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    @Override protected void onResume() {
        super.onResume();
        openedChatId = chatId;
        Notifier.clear(this, chatId);
        running = true;
        poll.post(this::pollNew);
        if (list != null) scrollBottom();
    }

    @Override protected void onPause() {
        super.onPause();
        running = false;
        poll.removeCallbacksAndMessages(null);
    }

    @Override protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        int newId = intent.getIntExtra("chat_id", 0);
        if (newId != 0 && newId != chatId) {
            finish();
            startActivity(intent);
            return;
        }
        Notifier.clear(this, chatId);
        loadInitial();
        scrollBottom();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (openedChatId == chatId) openedChatId = 0;
    }
}
