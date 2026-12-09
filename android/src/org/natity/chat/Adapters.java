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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 各种列表适配器（头像 + 昵称） */
class ChatListAdapter extends BaseAdapter {
    private final Context ctx;
    private List<Models.Chat> data = new ArrayList<>();
    private java.util.Set<Integer> unread = new java.util.HashSet<>();
    private java.util.Set<Integer> muted = new java.util.HashSet<>();

    ChatListAdapter(Context c) { ctx = c; }

    void setData(List<Models.Chat> d) { data = d; notifyDataSetChanged(); }

    void setMuted(java.util.Set<Integer> ids) {
        muted = ids == null ? new java.util.HashSet<>() : ids;
        notifyDataSetChanged();
    }

    void setUnread(java.util.Set<Integer> ids) {
        unread = ids == null ? new java.util.HashSet<>() : ids;
        notifyDataSetChanged();
    }

    @Override public int getCount() { return data.size(); }
    @Override public Object getItem(int i) { return data.get(i); }
    @Override public long getItemId(int i) { return data.get(i).id; }

    @Override public View getView(int i, View reused, ViewGroup parent) {
        Models.Chat c = data.get(i);

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        UiKit.pad(row, ctx, 16, 9, 16, 9);
        row.setBackgroundColor(0x00000000);

        // 头像 + 未读角标
        android.widget.FrameLayout avBox = new android.widget.FrameLayout(ctx);
        int avSize = Ui.dp(ctx, 48);
        LinearLayout.LayoutParams avlp = new LinearLayout.LayoutParams(avSize, avSize);
        avlp.setMargins(0, 0, Ui.dp(ctx, 2), 0);
        avBox.setLayoutParams(avlp);
        avBox.setClipChildren(false);
        avBox.setClipToPadding(false);

        ImageView av = new ImageView(ctx);
        av.setLayoutParams(new android.widget.FrameLayout.LayoutParams(avSize, avSize));

        Models.User other = null;
        if ("private".equals(c.type)) {
            for (Models.User m : c.members) {
                if (m.id != Api.myId()) { other = m; break; }
            }
            if (other == null && !c.members.isEmpty()) other = c.members.get(0);
        }
        String displayTitle = c.title;
        if ("private".equals(c.type) && other != null
                && (displayTitle == null || displayTitle.isEmpty()
                    || displayTitle.equals(Api.myNick()))) {
            displayTitle = other.nickname;
        }
        if (other != null) Avatar.bind(ctx, av, other, 48);
        else av.setImageBitmap(Ui.avatar(c.title, avSize, c.id));
        avBox.addView(av);

        if (unread.contains(c.id)) {
            TextView badge = new TextView(ctx);
            badge.setText("");
            badge.setBackground(Ui.round(muted.contains(c.id) ? 0xFF5A6068 : 0xFFF04438,
                    Ui.dp(ctx, 7)));
            android.widget.FrameLayout.LayoutParams blp =
                    new android.widget.FrameLayout.LayoutParams(Ui.dp(ctx, 13), Ui.dp(ctx, 13));
            blp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;
            blp.setMargins(0, Ui.dp(ctx, 1), Ui.dp(ctx, 1), 0);
            avBox.addView(badge, blp);
        }
        row.addView(avBox);

        // 中间：标题 + 预览
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMargins(Ui.dp(ctx, 12), 0, Ui.dp(ctx, 8), 0);
        col.setLayoutParams(clp);

        LinearLayout line1 = new LinearLayout(ctx);
        line1.setOrientation(LinearLayout.HORIZONTAL);
        line1.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView t = new TextView(ctx);
        t.setText(displayTitle);
        t.setTextSize(16f);
        t.setTextColor(0xFFE8EAED);
        t.setTypeface(null, 1);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        line1.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        boolean official = ("private".equals(c.type) && other != null
                && ("admin".equals(other.role) || "service".equals(other.role)));
        if ("group".equals(c.type)) {
            TextView hash = new TextView(ctx);
            hash.setText("#");
            hash.setTextSize(14);
            hash.setTextColor(0xFF0A84FF);
            hash.setTypeface(null, 1);
            hash.setPadding(Ui.dp(ctx, 6), 0, 0, 0);
            line1.addView(hash);
        } else if (official) {
            TextView badge = UiKit.officialBadge(ctx);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.setMargins(Ui.dp(ctx, 6), 0, 0, 0);
            line1.addView(badge, blp);
        }
        col.addView(line1);

        String preview = c.subtitle();
        if ("group".equals(c.type) && c.last != null && c.last.senderId != Api.myId()
                && !"system".equals(c.last.type)) {
            preview = Avatar.nameOf(c.last.senderId, "成员") + "：" + preview;
        }
        TextView sub = new TextView(ctx);
        sub.setText(preview);
        sub.setTextSize(13f);
        sub.setTextColor(0xFF8A9099);
        sub.setMaxLines(1);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        sub.setPadding(0, Ui.dp(ctx, 3), 0, 0);
        col.addView(sub);

        row.addView(col);

        // 右侧：时间
        TextView time = new TextView(ctx);
        time.setText(c.last != null ? Ui.time(c.last.createdAt) : "");
        time.setTextSize(12f);
        time.setTextColor(0xFF6E757F);
        time.setGravity(android.view.Gravity.TOP | android.view.Gravity.END);
        row.addView(time);

        return row;
    }
}

class FriendAdapter extends BaseAdapter {
    private final Context ctx;
    private List<Models.User> data = new ArrayList<>();

    FriendAdapter(Context c) { ctx = c; }

    void setData(List<Models.User> d) {
        data = d;
        Avatar.learn(d);
        notifyDataSetChanged();
    }

    @Override public int getCount() { return data.size(); }
    @Override public Object getItem(int i) { return data.get(i); }
    @Override public long getItemId(int i) { return data.get(i).id; }

    @Override public View getView(int i, View reused, ViewGroup parent) {
        Models.User u = data.get(i);
        LinearLayout row = UiKit.h(ctx);
        UiKit.pad(row, ctx, 14, 12, 14, 12);
        row.setBackground(UiKit.card(ctx, 16));
        row.setElevation(Ui.dp(ctx, 1));

        ImageView av = new ImageView(ctx);
        int s = Ui.dp(ctx, 44);
        av.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        Avatar.bind(ctx, av, u, 44);
        row.addView(av);

        LinearLayout col = UiKit.v(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(ctx, 12), 0, 0, 0);
        col.setLayoutParams(lp);
        col.addView(UiKit.title(ctx, u.nickname));
        col.addView(UiKit.small(ctx, "#" + u.no));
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

    void setData(List<Models.User> d) {
        data = d;
        Avatar.learn(d);
        notifyDataSetChanged();
    }

    void setSelected(int id) { selectedId = id; notifyDataSetChanged(); }

    int getSelected() { return selectedId; }

    @Override public int getCount() { return data.size(); }
    @Override public Object getItem(int i) { return data.get(i); }
    @Override public long getItemId(int i) { return data.get(i).id; }

    @Override public View getView(int i, View reused, ViewGroup parent) {
        Models.User u = data.get(i);
        LinearLayout row = UiKit.h(ctx);
        UiKit.pad(row, ctx, 14, 10, 14, 10);
        row.setBackground(UiKit.card(ctx, 14));

        ImageView av = new ImageView(ctx);
        int s = Ui.dp(ctx, 40);
        av.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        Avatar.bind(ctx, av, u, 40);
        row.addView(av);

        LinearLayout col = UiKit.v(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(ctx, 12), 0, 0, 0);
        col.setLayoutParams(lp);
        col.addView(UiKit.title(ctx, u.nickname));
        col.addView(UiKit.small(ctx, "#" + u.no));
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

    interface OnMsgLongClick { void onLongClick(Models.Msg m); }

    private OnMsgLongClick longClick;
    private final Context ctx;
    private final float density;
    private List<Models.Msg> data = new ArrayList<>();
    private final int myId;
    private final Map<Integer, String> names = new HashMap<>();
    private final Map<Integer, Models.User> users = new HashMap<>();

    MsgAdapter(Context c) {
        ctx = c;
        myId = Api.myId();
        density = c.getResources().getDisplayMetrics().density;
    }

    void setNames(List<Models.User> members) {
        names.clear();
        users.clear();
        if (members == null) return;
        for (Models.User u : members) {
            if (u == null) continue;
            names.put(u.id, u.nickname);
            users.put(u.id, u);
        }
        Avatar.learn(members);
    }

    void setOnMsgLongClick(OnMsgLongClick l) { longClick = l; }

    void setData(List<Models.Msg> d) { data = d; notifyDataSetChanged(); }

    void remove(Models.Msg m) {
        data.remove(m);
        notifyDataSetChanged();
    }

    void markRecalled(Models.Msg m, String reason) {
        m.type = "recalled";
        m.content = (reason == null || reason.isEmpty()) ? "消息已被撤回" : reason;
        m.fileId = "";
        m.recalled = 1;
        notifyDataSetChanged();
    }

    void append(List<Models.Msg> more) { data.addAll(more); notifyDataSetChanged(); }

    List<Models.Msg> all() { return data; }

    @Override public int getCount() { return data.size(); }
    @Override public Object getItem(int i) { return data.get(i); }
    @Override public long getItemId(int i) { return data.get(i).id; }

    private String nameOf(int id) {
        String n = names.get(id);
        return (n == null || n.isEmpty()) ? "成员" : n;
    }

    private boolean needTime(int i) {
        if (i == 0) return true;
        Models.Msg cur = data.get(i), prev = data.get(i - 1);
        return cur.createdAt - prev.createdAt > 300;
    }

    @Override public View getView(int i, View reused, ViewGroup parent) {
        Models.Msg m = data.get(i);
        boolean mine = m.senderId == myId;

        LinearLayout wrap = UiKit.v(ctx);
        UiKit.pad(wrap, ctx, 12, 0, 12, 0);

        // 时间分隔
        if (needTime(i)) {
            TextView time = UiKit.text(ctx, Ui.timeLabel(m.createdAt), 10.5f, 0xFF5C626B, false);
            time.setGravity(Gravity.CENTER);
            UiKit.pad(time, ctx, 0, 12, 0, 10);
            wrap.addView(time);
        }

        if ("recalled".equals(m.type) || "system".equals(m.type)) {
            String label = "recalled".equals(m.type) ? m.content : m.content;
            TextView sys = UiKit.text(ctx, label, 11.5f, 0xFF9AA0A8, false);
            sys.setGravity(Gravity.CENTER);
            UiKit.pad(sys, ctx, 0, 8, 0, 8);
            wrap.addView(sys);
            return wrap;
        }

        LinearLayout row = UiKit.h(ctx);
        row.setGravity(mine ? Gravity.RIGHT : Gravity.LEFT);
        UiKit.pad(row, ctx, 0, 4, 0, 4);

        LinearLayout col = UiKit.v(ctx);
        col.setGravity(mine ? Gravity.RIGHT : Gravity.LEFT);

        if (!mine) {
            TextView name = UiKit.text(ctx, nameOf(m.senderId), 11.5f, 0xFF8A9099, false);
            name.setPadding(Ui.dp(ctx, Bubble.tailWidth() + 2), 0, 0, Ui.dp(ctx, 3));
            col.addView(name);
        }

        View bubble = buildBubble(m, mine);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.setMargins(0, 0, 0, 0);
        col.addView(bubble, blp);

        ImageView av = new ImageView(ctx);
        int s = Ui.dp(ctx, 38);
        av.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        if (mine) {
            Avatar.bind(ctx, av, Api.myId(), Api.myNick(), Api.me.optString("avatar"), 38);
        } else {
            Models.User u = users.get(m.senderId);
            if (u != null) Avatar.bind(ctx, av, u, 38);
            else Avatar.bind(ctx, av, m.senderId, nameOf(m.senderId), "", 38);
        }

        if (mine) {
            row.addView(col);
            row.addView(UiKit.space(ctx, 6));
            row.addView(av);
        } else {
            row.addView(av);
            row.addView(UiKit.space(ctx, 6));
            row.addView(col);
        }

        wrap.addView(row);
        wrap.setOnLongClickListener(v -> {
            if (longClick != null && !"system".equals(m.type)) {
                longClick.onLongClick(m);
                return true;
            }
            return false;
        });
        return wrap;
    }

    private View buildBubble(Models.Msg m, boolean mine) {
        int padTail = Ui.dp(ctx, 8);

        if ("image".equals(m.type) || "sticker".equals(m.type)) {
            boolean sticker = "sticker".equals(m.type);
            int size = sticker ? 120 : 190;
            ImageView iv = new ImageView(ctx);
            int px = Ui.dp(ctx, size);
            iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
            iv.setScaleType(sticker ? ImageView.ScaleType.FIT_CENTER
                    : ImageView.ScaleType.CENTER_CROP);
            if (!sticker) iv.setBackground(Ui.round(0xFFEDEFF3, Ui.dp(ctx, 10)));
            String url = Api.fileUrl(m.fileId);
            iv.setContentDescription(url);
            ImageLoader.load(url, iv, size * 2);
            iv.setOnClickListener(v -> ImageActivity.open(ctx, url));
            return iv;
        }

        if ("file".equals(m.type)) {
            LinearLayout box = UiKit.v(ctx);
            box.setBackground(Ui.round(0xFF1F232A, Ui.dp(ctx, 10)));
            UiKit.pad(box, ctx, 14, 12, 14, 12);
            LinearLayout title = UiKit.h(ctx);
            TextView ico = UiKit.text(ctx, "📄", 18, 0xFF0A84FF, false);
            title.addView(ico);
            TextView name = UiKit.text(ctx, m.content.isEmpty() ? "文件" : m.content,
                    14, 0xFF101114, true);
            name.setMaxLines(2);
            UiKit.pad(name, ctx, 8, 0, 0, 0);
            title.addView(name);
            box.addView(title);
            TextView hint = UiKit.small(ctx, "点击下载");
            UiKit.pad(hint, ctx, 0, 6, 0, 0);
            box.addView(hint);
            box.setOnClickListener(v -> Downloader.save(ctx, m.fileId,
                    m.content.isEmpty() ? "file" : m.content));
            return box;
        }

        TextView t = new TextView(ctx);
        t.setText(m.content);
        t.setTextSize(15);
        t.setTextColor(mine ? Color.WHITE : 0xFFE8EAED);
        t.setBackground(mine ? Bubble.mine(density) : Bubble.other(density));
        int side = Ui.dp(ctx, 13);
        int tailPx = Ui.dp(ctx, Bubble.tailWidth());
        if (mine) {
            t.setPadding(side, Ui.dp(ctx, 9), side + tailPx, Ui.dp(ctx, 9));
        } else {
            t.setPadding(side + tailPx, Ui.dp(ctx, 9), side, Ui.dp(ctx, 9));
        }
        t.setMaxWidth(Ui.dp(ctx, 236));
        t.setLineSpacing(Ui.dp(ctx, 2), 1f);
        t.setTextIsSelectable(false);
        return t;
    }
}
