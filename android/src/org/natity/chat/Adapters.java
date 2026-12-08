package org.natity.chat;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 各种列表适配器 */
class ChatListAdapter extends BaseAdapter {
    private final Context ctx;
    private List<Models.Chat> data = new ArrayList<>();

    ChatListAdapter(Context c) { ctx = c; }

    void setData(List<Models.Chat> d) { data = d; notifyDataSetChanged(); }

    @Override public int getCount() { return data.size(); }
    @Override public Object getItem(int i) { return data.get(i); }
    @Override public long getItemId(int i) { return data.get(i).id; }

    @Override public View getView(int i, View reused, ViewGroup parent) {
        Models.Chat c = data.get(i);
        LinearLayout row = UiKit.h(ctx);
        UiKit.pad(row, ctx, 14, 10, 14, 10);
        row.setBackgroundColor(UiKit.CARD);

        row.addView(UiKit.avatar(ctx, c.title, c.id, 46));
        LinearLayout col = UiKit.v(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(ctx, 12), 0, 0, 0);
        col.setLayoutParams(lp);

        LinearLayout line1 = UiKit.h(ctx);
        TextView t = UiKit.title(ctx, c.title);
        line1.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView time = UiKit.small(ctx, c.last != null ? Ui.time(c.last.createdAt) : "");
        line1.addView(time);
        col.addView(line1);

        TextView sub = UiKit.sub(ctx, (c.type.equals("group") ? "群聊 · " : "")
                + c.subtitle());
        sub.setMaxLines(1);
        col.addView(sub);
        row.addView(col);
        return row;
    }
}

class FriendAdapter extends BaseAdapter {
    private final Context ctx;
    private List<Models.User> data = new ArrayList<>();

    FriendAdapter(Context c) { ctx = c; }

    void setData(List<Models.User> d) { data = d; notifyDataSetChanged(); }

    @Override public int getCount() { return data.size(); }
    @Override public Object getItem(int i) { return data.get(i); }
    @Override public long getItemId(int i) { return data.get(i).id; }

    @Override public View getView(int i, View reused, ViewGroup parent) {
        Models.User u = data.get(i);
        LinearLayout row = UiKit.h(ctx);
        UiKit.pad(row, ctx, 14, 10, 14, 10);
        row.setBackgroundColor(UiKit.CARD);
        row.addView(UiKit.avatar(ctx, u.nickname, u.id, 44));
        LinearLayout col = UiKit.v(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(ctx, 12), 0, 0, 0);
        col.setLayoutParams(lp);
        col.addView(UiKit.title(ctx, u.nickname));
        col.addView(UiKit.small(ctx, "@" + u.username));
        row.addView(col);
        return row;
    }
}

class UserAdapter extends BaseAdapter {
    private final Context ctx;
    private List<Models.User> data = new ArrayList<>();
    private final Runnable onClickUser;
    private int selectedId = -1;
    private final boolean selectMode;

    UserAdapter(Context c, boolean selectMode, Runnable onItem) {
        ctx = c;
        this.selectMode = selectMode;
        this.onClickUser = onItem;
    }

    void setData(List<Models.User> d) { data = d; notifyDataSetChanged(); }

    void setSelected(int id) { selectedId = id; notifyDataSetChanged(); }

    int getSelected() { return selectedId; }

    @Override public int getCount() { return data.size(); }
    @Override public Object getItem(int i) { return data.get(i); }
    @Override public long getItemId(int i) { return data.get(i).id; }

    @Override public View getView(int i, View reused, ViewGroup parent) {
        Models.User u = data.get(i);
        LinearLayout row = UiKit.h(ctx);
        UiKit.pad(row, ctx, 14, 10, 14, 10);
        row.setBackgroundColor(UiKit.CARD);
        row.addView(UiKit.avatar(ctx, u.nickname, u.id, 40));
        LinearLayout col = UiKit.v(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(ctx, 12), 0, 0, 0);
        col.setLayoutParams(lp);
        col.addView(UiKit.title(ctx, u.nickname));
        col.addView(UiKit.small(ctx, "@" + u.username));
        row.addView(col);

        if (selectMode) {
            TextView mark = UiKit.text(ctx, selectedId == u.id ? "✓" : "○", 20,
                    selectedId == u.id ? UiKit.ACCENT : 0xFFC9CDD4, true);
            row.addView(mark);
            row.setOnClickListener(v -> { selectedId = u.id; notifyDataSetChanged(); });
        } else if (!u.isFriend) {
            TextView add = UiKit.button(ctx, "添加", UiKit.ACCENT, Color.WHITE);
            add.setTextSize(13);
            UiKit.pad(add, ctx, 14, 6, 14, 6);
            row.addView(add);
            add.setOnClickListener(v -> {
                Api.friendRequest(u.id, "", new Api.Cb() {
                    @Override public void ok(org.json.JSONObject d) {
                        boolean auto = d.optBoolean("auto_accepted");
                        Ui.ui(() -> Ui.toast(ctx, auto ? "对方也申请过你，已互为好友"
                                : "申请已发送"));
                        add.setText("已申请");
                        add.setEnabled(false);
                    }
                    @Override public void err(String c, String m) { Ui.ui(() -> Ui.toast(ctx, m)); }
                });
            });
        } else {
            row.addView(UiKit.small(ctx, "已是好友"));
        }
        return row;
    }
}

class MsgAdapter extends BaseAdapter {
    private final Context ctx;
    private List<Models.Msg> data = new ArrayList<>();
    private final int myId;
    private final java.util.Map<Integer, String> names = new java.util.HashMap<>();

    MsgAdapter(Context c) {
        ctx = c;
        myId = Api.myId();
    }

    void setNames(java.util.List<Models.User> members) {
        names.clear();
        for (Models.User u : members) {
            if (u != null) names.put(u.id, u.nickname);
        }
    }

    private String nameOf(int id) {
        String n = names.get(id);
        return n == null ? "对方" : n;
    }

    void setData(List<Models.Msg> d) { data = d; notifyDataSetChanged(); }

    void append(List<Models.Msg> more) {
        data.addAll(more);
        notifyDataSetChanged();
    }

    List<Models.Msg> all() { return data; }

    @Override public int getCount() { return data.size(); }
    @Override public Object getItem(int i) { return data.get(i); }
    @Override public long getItemId(int i) { return data.get(i).id; }

    @Override public View getView(int i, View reused, ViewGroup parent) {
        Models.Msg m = data.get(i);
        boolean mine = m.senderId == myId;

        if ("system".equals(m.type)) {
            TextView sys = UiKit.text(ctx, m.content, 12, UiKit.SUB, false);
            sys.setGravity(Gravity.CENTER);
            UiKit.pad(sys, ctx, 20, 8, 20, 8);
            return sys;
        }

        LinearLayout row = UiKit.h(ctx);
        row.setGravity(mine ? Gravity.RIGHT : Gravity.LEFT);
        UiKit.pad(row, ctx, 12, 4, 12, 4);

        View bubble = buildBubble(m, mine);
        LinearLayout col = UiKit.v(ctx);
        col.setGravity(mine ? Gravity.RIGHT : Gravity.LEFT);
        col.addView(bubble);
        TextView t = UiKit.text(ctx, Ui.time(m.createdAt), 10, 0xFFB0B4BC, false);
        if (mine) t.setGravity(Gravity.RIGHT);
        col.addView(t);

        if (mine) {
            row.addView(col);
            row.addView(UiKit.space(ctx, 6));
            row.addView(UiKit.avatar(ctx, Api.myNick(), Api.myId(), 36));
        } else {
            row.addView(UiKit.avatar(ctx, nameOf(m.senderId), m.senderId, 36));
            row.addView(UiKit.space(ctx, 6));
            row.addView(col);
        }
        return row;
    }

    private View buildBubble(Models.Msg m, boolean mine) {
        if ("image".equals(m.type) || "sticker".equals(m.type)) {
            int size = "sticker".equals(m.type) ? 120 : 200;
            ImageView iv = new ImageView(ctx);
            int px = Ui.dp(ctx, size);
            iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackground(Ui.round(0xFFEDEFF3, Ui.dp(ctx, 10)));
            String url = Api.fileUrl(m.fileId);
            if ("sticker".equals(m.type)) iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setContentDescription(url);
            ImageLoader.load(url, iv, size * 2);
            iv.setOnClickListener(v -> ImageActivity.open(ctx, url));
            return iv;
        }

        if ("file".equals(m.type)) {
            LinearLayout box = UiKit.v(ctx);
            box.setBackground(Ui.roundStroke(0xFFFFFFFF, UiKit.LINE, Ui.dp(ctx, 10), Ui.dp(ctx, 1)));
            UiKit.pad(box, ctx, 12, 10, 12, 10);
            TextView name = UiKit.text(ctx, m.content.isEmpty() ? "文件" : m.content,
                    14, UiKit.TEXT, true);
            box.addView(name);
            box.addView(UiKit.small(ctx, "点击下载"));
            box.setOnClickListener(v -> Downloader.save(ctx, m.fileId,
                    m.content.isEmpty() ? "file" : m.content));
            return box;
        }

        TextView t = new TextView(ctx);
        t.setText(m.content);
        t.setTextSize(15);
        t.setTextColor(mine ? Color.WHITE : UiKit.TEXT);
        t.setTypeface(Typeface.DEFAULT);
        t.setBackground(Ui.round(mine ? UiKit.ACCENT : 0xFFFFFFFF, Ui.dp(ctx, 12)));
        int p = Ui.dp(ctx, 12);
        t.setPadding(p, Ui.dp(ctx, 9), p, Ui.dp(ctx, 9));
        t.setMaxWidth(Ui.dp(ctx, 250));
        return t;
    }
}
