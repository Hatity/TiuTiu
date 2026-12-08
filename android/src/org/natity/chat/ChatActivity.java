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

    private static final int REQ_IMAGE = 1001;
    private static final int REQ_FILE = 1002;

    private int chatId;
    private String title;
    private boolean isGroup;
    private MsgAdapter adapter;
    private ListView list;
    private EditText input;
    private LinearLayout panel;
    private boolean panelShown = false;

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
        title = getIntent().getStringExtra("title");
        if (title == null) title = "聊天";
        isGroup = getIntent().getBooleanExtra("is_group", false);

        LinearLayout root = UiKit.v(this);
        root.setBackgroundColor(UiKit.BG);

        TextView back = UiKit.text(this, "‹", 30, UiKit.ACCENT, false);
        UiKit.pad(back, this, 10, 0, 10, 4);
        back.setOnClickListener(v -> finish());
        root.addView(UiKit.topBar(this, title, back, null));
        root.addView(UiKit.divider(this));

        list = new ListView(this);
        list.setDividerHeight(0);
        list.setTranscriptMode(ListView.TRANSCRIPT_MODE_NORMAL);
        adapter = new MsgAdapter(this);
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        panel = UiKit.v(this);
        panel.setBackgroundColor(UiKit.CARD);
        panel.setVisibility(View.GONE);
        root.addView(panel);

        root.addView(UiKit.divider(this));
        root.addView(buildInputBar());
        setContentView(root);

        loadInitial();
        Api.chatDetail(chatId, new Api.Cb() {
            @Override public void ok(org.json.JSONObject d) {
                Models.Chat c = Models.Chat.parse(d);
                adapter.setNames(c.members);
            }
            @Override public void err(String code, String msg) { }
        });
    }

    private LinearLayout buildInputBar() {
        LinearLayout bar = UiKit.h(this);
        bar.setBackgroundColor(UiKit.CARD);
        UiKit.pad(bar, this, 8, 8, 8, 8);

        TextView emojiBtn = UiKit.text(this, "😊", 22, UiKit.TEXT, false);
        UiKit.pad(emojiBtn, this, 8, 4, 8, 4);
        emojiBtn.setOnClickListener(v -> togglePanel());
        bar.addView(emojiBtn);

        TextView imgBtn = UiKit.text(this, "🖼", 20, UiKit.TEXT, false);
        UiKit.pad(imgBtn, this, 8, 4, 8, 4);
        imgBtn.setOnClickListener(v -> pickImage());
        bar.addView(imgBtn);

        TextView fileBtn = UiKit.text(this, "📎", 20, UiKit.TEXT, false);
        UiKit.pad(fileBtn, this, 8, 4, 8, 4);
        fileBtn.setOnClickListener(v -> pickFile());
        bar.addView(fileBtn);

        input = new EditText(this);
        input.setHint("说点什么…");
        input.setTextSize(15);
        input.setBackground(Ui.round(0xFFF2F3F6, Ui.dp(this, 18)));
        UiKit.pad(input, this, 14, 8, 14, 8);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMaxLines(4);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ilp.setMargins(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        bar.addView(input, ilp);

        TextView send = UiKit.button(this, "发送", UiKit.ACCENT, Color.WHITE);
        send.setTextSize(14);
        UiKit.pad(send, this, 14, 8, 14, 8);
        send.setOnClickListener(v -> sendText());
        bar.addView(send);
        return bar;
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
        running = true;
        poll.post(this::pollNew);
    }

    @Override protected void onPause() {
        super.onPause();
        running = false;
        poll.removeCallbacksAndMessages(null);
    }
}
