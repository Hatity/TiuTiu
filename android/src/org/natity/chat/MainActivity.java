package org.natity.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/** 主界面：消息 / 通讯录 / 我 */
public class MainActivity extends Activity {

    private FrameLayout content;
    private TextView tabChats, tabFriends, tabMe;
    private LinearLayout tabChatsBox, tabFriendsBox, tabMeBox;
    private ListView chatList, friendList;
    private ChatListAdapter chatAdapter;
    private FriendAdapter friendAdapter;
    private LinearLayout meView;
    private int tab = 0;
    private LinearLayout header;
    private android.widget.ImageView headerAvatar;
    private android.widget.ImageView meAvatar;
    private boolean headerShown = true;

    private final Handler poll = new Handler(Looper.getMainLooper());
    private boolean running = true;
    private final java.util.Map<Integer, Integer> lastMsgId = new java.util.HashMap<>();
    private boolean notifyPrimed = false;
    private final Runnable pollTask = new Runnable() {
        @Override public void run() {
            if (!running) return;
            if (tab == 0) loadChats();
            poll.postDelayed(this, 4000);
        }
    };

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        Notifier.requestPermission(this);
        Api.load(this);
        ImageLoader.init(this);
        if (Api.token.isEmpty()) { finish(); return; }

        LinearLayout root = UiKit.v(this);
        root.setBackgroundColor(0xFF0E1013);

        // ---------- 可收起的头部 ----------
        header = UiKit.v(this);
        header.setBackgroundColor(0xFF0E1013);
        UiKit.pad(header, this, 16, 16, 16, 10);

        LinearLayout userRow = UiKit.h(this);
        headerAvatar = new android.widget.ImageView(this);
        int avSize = Ui.dp(this, 40);
        headerAvatar.setLayoutParams(new LinearLayout.LayoutParams(avSize, avSize));
        Avatar.bind(this, headerAvatar, Api.myId(), Api.myNick(),
                Api.me.optString("avatar"), 40);
        userRow.addView(headerAvatar);

        LinearLayout nameCol = UiKit.v(this);
        LinearLayout.LayoutParams nclp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nclp.setMargins(Ui.dp(this, 10), 0, 0, 0);
        nameCol.setLayoutParams(nclp);

        final TextView meName = UiKit.text(this, Api.myNick(), 18, 0xFFE8EAED, true);
        nameCol.addView(meName);

        TextView meState = UiKit.text(this, "● 在线", 11.5f, 0xFF8A9099, false);
        meState.setPadding(0, Ui.dp(this, 2), 0, 0);
        nameCol.addView(meState);
        userRow.addView(nameCol);

        android.widget.ImageView plus = UiKit.icon(this, R.drawable.ic_plus, 26, 0xFFE8EAED);
        plus.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                Ui.dp(this, 44), Ui.dp(this, 44));
        plus.setLayoutParams(plp);
        plus.setOnClickListener(v -> showMenu());
        userRow.addView(plus);
        header.addView(userRow);

        // 搜索条
        LinearLayout searchBox = UiKit.h(this);
        searchBox.setBackground(UiKit.glass(this, 12));
        UiKit.pad(searchBox, this, 12, 8, 12, 8);
        searchBox.addView(UiKit.icon(this, R.drawable.ic_search, 16, 0xFF8A9099));
        TextView searchHint = UiKit.text(this, "搜索", 13, 0xFF6E757F, false);
        UiKit.pad(searchHint, this, 8, 0, 0, 0);
        searchBox.addView(searchHint);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(0, Ui.dp(this, 10), 0, 0);
        searchBox.setLayoutParams(slp);
        searchBox.setOnClickListener(v -> toastSearch());
        header.addView(searchBox);

        root.addView(header);


        content = new FrameLayout(this);
        content.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(content);

        root.addView(UiKit.divider(this));
        LinearLayout tabbar = UiKit.h(this);
        tabbar.setBackgroundColor(0xFF12151A);
        tabbar.setElevation(Ui.dp(this, 8));
        tabChatsBox = navItem("消息", R.drawable.ic_tab_chat);
        tabFriendsBox = navItem("通讯录", R.drawable.ic_tab_contacts);
        tabMeBox = navItem("我", R.drawable.ic_tab_me);
        tabChats = (TextView) tabChatsBox.getTag();
        tabFriends = (TextView) tabFriendsBox.getTag();
        tabMe = (TextView) tabMeBox.getTag();
        tabbar.addView(tabChatsBox, new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1f));
        tabbar.addView(tabFriendsBox, new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1f));
        tabbar.addView(tabMeBox, new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1f));
        root.addView(tabbar);
        setContentView(root);

        tabChatsBox.setOnClickListener(v -> switchTab(0));
        tabFriendsBox.setOnClickListener(v -> switchTab(1));
        tabMeBox.setOnClickListener(v -> switchTab(2));

        buildChats();
        buildFriends();
        buildMe();
        switchTab(0);
        if (AdminBuild.ADMIN) {
            startActivity(new android.content.Intent(this, AdminPanelActivity.class));
            finish();
            return;
        }
        ensureSession();
    }

    /** 启动时校验 token，失效就回登录页 */
    private void ensureSession() {
        Api.me(new Api.Cb() {
            @Override public void ok(org.json.JSONObject d) {
                Api.me = d;
                Api.save(MainActivity.this);
            }
            @Override public void err(String code, String msg) {
                if ("UNAUTHORIZED".equals(code)) {
                    Api.logout(MainActivity.this);
                    startActivity(new Intent(MainActivity.this, LoginActivity.class));
                    finish();
                }
            }
        });
    }


    private void toastSearch() {
        new AlertDialog.Builder(this)
                .setTitle("搜索")
                .setMessage("会话搜索正在打磨中，暂时可以在「通讯录」里按昵称找人。")
                .setPositiveButton("知道了", null)
                .show();
    }

    private LinearLayout navItem(String label, int iconRes) {
        LinearLayout box = UiKit.v(this);
        box.setGravity(Gravity.CENTER);
        android.widget.ImageView ic = UiKit.icon(this, iconRes, 22, UiKit.SUB);
        box.addView(ic);
        TextView t = UiKit.text(this, label, 10.5f, UiKit.SUB, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(this, 3), 0, 0);
        box.addView(t);
        box.setTag(t);
        return box;
    }

    private void tintNav(LinearLayout box, boolean on) {
        int color = on ? UiKit.ACCENT : UiKit.SUB;
        ((TextView) box.getTag()).setTextColor(color);
        View icon = box.getChildAt(0);
        if (icon instanceof android.widget.ImageView) {
            ((android.widget.ImageView) icon).setColorFilter(color);
        }
    }

    private void switchTab(int i) {
        tab = i;
        content.removeAllViews();
        LinearLayout[] boxes = {tabChatsBox, tabFriendsBox, tabMeBox};
        for (int k = 0; k < 3; k++) tintNav(boxes[k], k == i);

        if (i == 0) {
            content.addView(chatList);
            loadChats();
        } else if (i == 1) {
            showContacts();
        } else {
            content.addView(meView);
            refreshMe();
        }

        // 头部只在「消息」页显示
        if (header != null) {
            if (i == 0) {
                header.setVisibility(View.VISIBLE);
                header.animate().translationY(0f).alpha(1f).setDuration(150).start();
                headerShown = true;
            } else {
                header.setVisibility(View.GONE);
                headerShown = false;
            }
        }
    }

    // ------------------------------------------------------------ 消息
    private void buildChats() {
        chatAdapter = new ChatListAdapter(this);
        chatList = new ListView(this);
        chatList.setDivider(new android.graphics.drawable.ColorDrawable(0x00000000));
        chatList.setDividerHeight(0);
        chatList.setPadding(0, 0, 0, 0);
        chatList.setClipToPadding(false);
        chatList.setVerticalScrollBarEnabled(false);
        chatList.setSelector(new android.graphics.drawable.ColorDrawable(0x00000000));
        chatList.setAdapter(chatAdapter);
        chatList.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(android.widget.AbsListView v, int st) { }
            @Override public void onScroll(android.widget.AbsListView v, int first, int visible, int total) {
                if (tab != 0 || header.getVisibility() != View.VISIBLE) return;
                if (first > 0 && headerShown) {
                    headerShown = false;
                    header.animate().translationY(-header.getHeight()).alpha(0f).setDuration(180).start();
                } else if (first == 0 && !headerShown) {
                    headerShown = true;
                    header.animate().translationY(0f).alpha(1f).setDuration(180).start();
                }
            }
        });
        chatList.setOnItemClickListener((p, v, pos, id) -> {
            Models.Chat c = (Models.Chat) chatAdapter.getItem(pos);
            markSeen(c);
            ChatActivity.open(this, c.id, c.title, c.type.equals("group"));
        });
        chatList.setOnItemLongClickListener((p, v, pos, id) -> {
            Models.Chat c = (Models.Chat) chatAdapter.getItem(pos);
            showChatMenu(c);
            return true;
        });
    }

    private void loadChats() {
        Api.chats(new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                List<Models.Chat> list = Models.Chat.parseList(a);
                android.content.SharedPreferences sp = chatPrefs();
                List<Models.Chat> filtered = new java.util.ArrayList<>();
                for (Models.Chat c : list) {
                    if (!sp.getBoolean("hide_" + c.id, false)) filtered.add(c);
                }
                java.util.Collections.sort(filtered, (x, y) -> {
                    boolean px = sp.getBoolean("pin_" + x.id, false);
                    boolean py = sp.getBoolean("pin_" + y.id, false);
                    if (px != py) return px ? -1 : 1;
                    long tx = x.last != null ? x.last.createdAt : 0;
                    long ty = y.last != null ? y.last.createdAt : 0;
                    return Long.compare(ty, tx);
                });
                java.util.Set<Integer> mutedIds = new java.util.HashSet<>();
                for (Models.Chat c : filtered) {
                    if (sp.getBoolean("mute_" + c.id, false)) mutedIds.add(c.id);
                }
                chatAdapter.setMuted(mutedIds);
                chatAdapter.setData(filtered);
                chatAdapter.setUnread(unreadOf(filtered));
                notifyNewMessages(filtered, mutedIds);
            }
            @Override public void err(String c, String m) {
                Ui.toast(MainActivity.this, m);
            }
        });
    }



    private boolean noticeShown = false;
    private String pendingUpdate = "";

    private void checkNotices() {
        if (noticeShown) return;
        Api.notices(new Api.ArrCb() {
            @Override public void ok(JSONArray arr) {
                if (arr.length() == 0) return;
                showNotices(arr);
            }
            @Override public void err(String c, String msg) {}
        });
    }

    private void showNotices(JSONArray arr) {
        if (isFinishing() || noticeShown) return;
        noticeShown = true;

        StringBuilder sb = new StringBuilder();
        final java.util.List<Integer> ids = new java.util.ArrayList<>();
        String title = "通知";
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            ids.add(o.optInt("id"));
            if (i == 0) title = o.optString("title", "通知");
            sb.append(o.optString("body")).append("\n\n");
        }

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(sb.toString().trim())
                .setPositiveButton("知道了", (d, w) -> {
                    Api.markNoticesRead(ids, new Api.Cb() {
                        @Override public void ok(JSONObject r) {}
                        @Override public void err(String c, String m) {}
                    });
                    noticeShown = false;
                })
                .setCancelable(false);
        if (!pendingUpdate.isEmpty()) {
            final String v = pendingUpdate;
            b.setNeutralButton("更新到 " + v, (d, w) -> {
                Api.markNoticesRead(ids, new Api.Cb() {
                    @Override public void ok(JSONObject r) {}
                    @Override public void err(String c, String m) {}
                });
                noticeShown = false;
                Updater.prompt(MainActivity.this, v);
            });
        }
        b.show();
    }

    private static long parseNo(String no) {
        if (no == null || no.isEmpty()) return Long.MAX_VALUE;
        try {
            return Long.parseLong(no.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return Long.MAX_VALUE;
        }
    }

    private void notifyNewMessages(List<Models.Chat> list,
                                   java.util.Set<Integer> mutedIds) {
        for (Models.Chat c : list) {
            if (c.last == null) continue;
            int prev = lastMsgId.containsKey(c.id) ? lastMsgId.get(c.id) : 0;
            lastMsgId.put(c.id, c.last.id);
            if (!notifyPrimed) continue;
            if (c.last.id <= prev) continue;
            if (c.last.senderId == Api.myId()) continue;
            if (c.id == ChatActivity.openedChatId) continue;
            if (mutedIds != null && mutedIds.contains(c.id)) continue;

            String type = c.last.type == null ? "text" : c.last.type;
            String body;
            if ("image".equals(type)) body = "[图片]";
            else if ("sticker".equals(type)) body = "[表情]";
            else if ("file".equals(type)) body = "[文件] " + c.last.content;
            else body = c.last.content;

            String title = c.title;
            if ("group".equals(c.type)) {
                String who = c.last.senderName == null || c.last.senderName.isEmpty()
                        ? "群成员" : c.last.senderName;
                body = who + "：" + body;
            }
            Notifier.post(this, c.id, title, body, "group".equals(c.type));
        }
        notifyPrimed = true;
    }

    // ------------------------------------------------------------ 未读
    private android.content.SharedPreferences seen() {
        return getSharedPreferences("seen", MODE_PRIVATE);
    }

    private void markSeen(Models.Chat c) {
        if (c.last == null) return;
        seen().edit().putInt("c" + c.id, c.last.id).apply();
        if (chatAdapter != null) chatAdapter.setUnread(unreadOf(
                Models.Chat.parseList(new JSONArray())));
    }

    private java.util.Set<Integer> unreadOf(List<Models.Chat> list) {
        java.util.Set<Integer> out = new java.util.HashSet<>();
        android.content.SharedPreferences sp = seen();
        for (Models.Chat c : list) {
            if (c.last == null) continue;
            int lastSeen = sp.getInt("c" + c.id, 0);
            if (c.last.id > lastSeen && c.last.senderId != Api.myId()) {
                out.add(c.id);
            }
        }
        return out;
    }

    // ------------------------------------------------------------ 通讯录
    private void buildFriends() {
        friendAdapter = new FriendAdapter(this);
        friendList = new ListView(this);
        friendList.setDivider(new android.graphics.drawable.ColorDrawable(0x00000000));
        friendList.setDividerHeight(Ui.dp(this, 8));
        friendList.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        friendList.setClipToPadding(false);
        friendList.setSelector(new android.graphics.drawable.ColorDrawable(0x00000000));
        friendList.setBackgroundColor(0xFF0E1013);
        friendList.setAdapter(friendAdapter);
        friendList.setOnItemClickListener((p, v, pos, id) -> {
            Models.User u = (Models.User) friendAdapter.getItem(pos);
            Api.privateChat(u.id, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    Models.Chat c = Models.Chat.parse(d);
                    Ui.ui(() -> ChatActivity.open(MainActivity.this, c.id, c.title, false));
                }
                @Override public void err(String c, String m) {
                    Ui.ui(() -> Ui.toast(MainActivity.this, m));
                }
            });
        });
    }

    private void loadFriends() {
        Api.friends(new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                friendAdapter.setData(Models.User.parseList(a));
            }
            @Override public void err(String c, String m) {
                Ui.toast(MainActivity.this, m);
            }
        });
    }


    // ------------------------------------------------------------ 通讯录
    private LinearLayout contactsView;
    private LinearLayout contactsList;
    private int contactsTab = 0;   // 0 好友 1 群聊

    private void showContacts() {
        if (contactsView == null) buildContacts();
        content.addView(contactsView);
        refreshContacts();
    }

    private void buildContacts() {
        contactsView = UiKit.v(this);
        contactsView.setBackgroundColor(0xFF0E1013);

        // 顶部：返回栏（头像 + 通讯录 + 加人）
        LinearLayout bar = UiKit.h(this);
        bar.setBackgroundColor(0xFF0E1013);
        UiKit.pad(bar, this, 16, 14, 12, 10);

        android.widget.ImageView av = new android.widget.ImageView(this);
        int avSize = Ui.dp(this, 34);
        av.setLayoutParams(new LinearLayout.LayoutParams(avSize, avSize));
        Avatar.bind(this, av, Api.myId(), Api.myNick(), Api.me.optString("avatar"), 34);
        bar.addView(av);

        TextView title = UiKit.text(this, "通讯录", 19, 0xFFE8EAED, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMargins(Ui.dp(this, 10), 0, 0, 0);
        bar.addView(title, tlp);

        android.widget.ImageView add = UiKit.icon(this, R.drawable.ic_plus, 24, 0xFFE8EAED);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                Ui.dp(this, 40), Ui.dp(this, 40));
        add.setLayoutParams(alp);
        add.setOnClickListener(v -> startActivity(new Intent(this, AddFriendActivity.class)));
        bar.addView(add);
        contactsView.addView(bar);

        // 搜索框
        LinearLayout searchBox = UiKit.h(this);
        searchBox.setBackground(UiKit.glass(this, 12));
        UiKit.pad(searchBox, this, 12, 8, 12, 8);
        searchBox.addView(UiKit.icon(this, R.drawable.ic_search, 16, 0xFF8A9099));
        TextView hint = UiKit.text(this, "搜索", 13, 0xFF6E757F, false);
        UiKit.pad(hint, this, 8, 0, 0, 0);
        searchBox.addView(hint);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 6));
        searchBox.setLayoutParams(slp);
        searchBox.setOnClickListener(v -> toastSearch());
        contactsView.addView(searchBox);

        // 新的朋友 / 群聊通知
        LinearLayout entries = UiKit.v(this);
        entries.setBackgroundColor(0xFF14171C);
        contactsView.addView(entries);
        contactEntry(entries, "新的朋友", this::showRequests);
        contactEntry(entries, "群聊", () -> {
            contactsTab = 1;
            refreshContacts();
        });

        // 好友 / 群聊 切换
        LinearLayout tabs = UiKit.h(this);
        tabs.setBackgroundColor(0xFF0E1013);
        UiKit.pad(tabs, this, 16, 12, 16, 6);

        final TextView tabFriend = UiKit.text(this, "好友", 14.5f, 0xFFE8EAED, true);
        final TextView tabGroup = UiKit.text(this, "群聊", 14.5f, 0xFF8A9099, false);
        tabFriend.setGravity(Gravity.CENTER);
        tabGroup.setGravity(Gravity.CENTER);
        UiKit.pad(tabFriend, this, 0, 8, 0, 8);
        UiKit.pad(tabGroup, this, 0, 8, 0, 8);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tabs.addView(tabFriend, half);
        tabs.addView(tabGroup, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tabFriend.setOnClickListener(v -> { contactsTab = 0; refreshContacts(); });
        tabGroup.setOnClickListener(v -> { contactsTab = 1; refreshContacts(); });
        contactsView.addView(tabs);

        final TextView[] tabRefs = {tabFriend, tabGroup};
        this.contactsTabs = tabRefs;

        // 列表
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        contactsList = UiKit.v(this);
        scroll.addView(contactsList);
        contactsView.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private TextView[] contactsTabs;

    private void contactEntry(LinearLayout parent, String label, Runnable action) {
        LinearLayout row = UiKit.h(this);
        UiKit.pad(row, this, 16, 14, 16, 14);
        TextView t = UiKit.text(this, label, 15.5f, 0xFFE8EAED, false);
        row.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        android.widget.ImageView chev = UiKit.icon(this, R.drawable.ic_back, 15, 0xFF3C424B);
        chev.setRotation(180f);
        row.addView(chev);
        row.setOnClickListener(v -> action.run());
        parent.addView(row);
        View line = new View(this);
        line.setBackgroundColor(0xFF1C2027);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        llp.setMargins(Ui.dp(this, 16), 0, 0, 0);
        parent.addView(line, llp);
    }

    private void refreshContacts() {
        if (contactsTabs != null) {
            contactsTabs[0].setTextColor(contactsTab == 0 ? 0xFFE8EAED : 0xFF8A9099);
            contactsTabs[0].setTypeface(null, contactsTab == 0 ? 1 : 0);
            contactsTabs[1].setTextColor(contactsTab == 1 ? 0xFFE8EAED : 0xFF8A9099);
            contactsTabs[1].setTypeface(null, contactsTab == 1 ? 1 : 0);
        }
        contactsList.removeAllViews();
        contactsList.addView(smallLine("加载中…"));

        if (contactsTab == 0) {
            Api.friends(new Api.ArrCb() {
                @Override public void ok(JSONArray a) {
                    contactsList.removeAllViews();
                    if (a.length() == 0) {
                        contactsList.addView(bigHint("还没有好友",
                                "点右上角 ＋ 添加好友"));
                        return;
                    }
                    java.util.List<Models.User> users = Models.User.parseList(a);
                    java.util.Collections.sort(users, (x, y) -> {
                        long nx = parseNo(x.no), ny = parseNo(y.no);
                        if (nx != ny) return Long.compare(nx, ny);
                        return x.nickname.compareTo(y.nickname);
                    });
                    contactsList.addView(sectionTitle("我的好友  " + a.length()));
                    for (Models.User u : users) {
                        contactsList.addView(friendRow(u));
                    }
                }
                @Override public void err(String c, String m) {
                    contactsList.removeAllViews();
                    contactsList.addView(smallLine(m));
                }
            });
        } else {
            Api.chats(new Api.ArrCb() {
                @Override public void ok(JSONArray a) {
                    contactsList.removeAllViews();
                    java.util.List<Models.Chat> groups = new java.util.ArrayList<>();
                    java.util.List<Models.Chat> all = Models.Chat.parseList(a);
                    for (Models.Chat c : all) if ("group".equals(c.type)) groups.add(c);
                    if (groups.isEmpty()) {
                        contactsList.addView(bigHint("还没有群聊",
                                "点右上角 ＋ → 新建群聊"));
                        return;
                    }
                    contactsList.addView(sectionTitle("我的群聊  " + groups.size()));
                    for (Models.Chat c : groups) contactsList.addView(groupRow(c));
                }
                @Override public void err(String c, String m) {
                    contactsList.removeAllViews();
                    contactsList.addView(smallLine(m));
                }
            });
        }
    }

    private TextView sectionTitle(String text) {
        TextView t = UiKit.text(this, text, 12, 0xFF6E757F, false);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 6));
        return t;
    }

    private TextView smallLine(String text) {
        TextView t = UiKit.text(this, text, 12.5f, 0xFF6E757F, false);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        return t;
    }

    private LinearLayout bigHint(String title, String sub) {
        LinearLayout box = UiKit.v(this);
        box.setGravity(Gravity.CENTER);
        box.setPadding(0, Ui.dp(this, 60), 0, 0);
        TextView t = UiKit.text(this, title, 15, 0xFF8A9099, false);
        t.setGravity(Gravity.CENTER);
        box.addView(t);
        TextView s = UiKit.text(this, sub, 12.5f, 0xFF5C626B, false);
        s.setGravity(Gravity.CENTER);
        s.setPadding(0, Ui.dp(this, 6), 0, 0);
        box.addView(s);
        return box;
    }

    private View friendRow(Models.User u) {
        LinearLayout row = UiKit.h(this);
        UiKit.pad(row, this, 16, 9, 16, 9);

        android.widget.ImageView av = new android.widget.ImageView(this);
        int avSize = Ui.dp(this, 44);
        av.setLayoutParams(new LinearLayout.LayoutParams(avSize, avSize));
        Avatar.bind(this, av, u, 44);
        row.addView(av);

        LinearLayout col = UiKit.v(this);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMargins(Ui.dp(this, 12), 0, 0, 0);
        col.setLayoutParams(clp);
        LinearLayout nameRow = UiKit.h(this);
        nameRow.addView(UiKit.text(this, u.nickname, 15.5f, 0xFFE8EAED, false));
        if ("admin".equals(u.role) || "service".equals(u.role)) {
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.setMargins(Ui.dp(this, 6), 0, 0, 0);
            nameRow.addView(UiKit.officialBadge(this), blp);
        }
        col.addView(nameRow);
        TextView handle = UiKit.text(this, "#" + u.no, 12, 0xFF6E757F, false);
        handle.setPadding(0, Ui.dp(this, 2), 0, 0);
        col.addView(handle);
        row.addView(col);

        row.setOnClickListener(v -> Api.privateChat(u.id, new Api.Cb() {
            @Override public void ok(JSONObject d) {
                Models.Chat c = Models.Chat.parse(d);
                Ui.ui(() -> ChatActivity.open(MainActivity.this, c.id, c.title, false));
            }
            @Override public void err(String code, String msg) { Ui.toast(MainActivity.this, msg); }
        }));
        return row;
    }

    private View groupRow(Models.Chat c) {
        LinearLayout row = UiKit.h(this);
        UiKit.pad(row, this, 16, 9, 16, 9);

        android.widget.ImageView av = new android.widget.ImageView(this);
        int avSize = Ui.dp(this, 44);
        av.setLayoutParams(new LinearLayout.LayoutParams(avSize, avSize));
        av.setImageBitmap(Ui.avatar(c.title, avSize, c.id));
        row.addView(av);

        LinearLayout col = UiKit.v(this);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMargins(Ui.dp(this, 12), 0, 0, 0);
        col.setLayoutParams(clp);
        col.addView(UiKit.text(this, c.title, 15.5f, 0xFFE8EAED, false));
        TextView meta = UiKit.text(this, c.members.size() + " 人", 12, 0xFF6E757F, false);
        meta.setPadding(0, Ui.dp(this, 2), 0, 0);
        col.addView(meta);
        row.addView(col);

        row.setOnClickListener(v -> ChatActivity.open(this, c.id, c.title, true));
        return row;
    }

    private void showRequests() {
        Api.friendRequests(new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                if (a.length() == 0) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("新的朋友").setMessage("暂时没有好友申请")
                            .setPositiveButton("知道了", null).show();
                    return;
                }
                LinearLayout box = UiKit.v(MainActivity.this);
                box.setPadding(Ui.dp(MainActivity.this, 16), Ui.dp(MainActivity.this, 8),
                        Ui.dp(MainActivity.this, 16), 0);
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o == null) continue;
                    box.addView(requestRow(o));
                }
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("新的朋友")
                        .setView(box)
                        .setPositiveButton("关闭", null)
                        .show();
            }
            @Override public void err(String c, String m) { Ui.toast(MainActivity.this, m); }
        });
    }

    private View requestRow(JSONObject o) {
        LinearLayout row = UiKit.h(this);
        row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

        LinearLayout col = UiKit.v(this);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(UiKit.text(this, o.optString("nickname"), 15, 0xFFE8EAED, false));
        TextView note = UiKit.text(this, o.optString("note", "请求添加你为好友"),
                12, 0xFF6E757F, false);
        note.setPadding(0, Ui.dp(this, 2), 0, 0);
        col.addView(note);
        row.addView(col);

        final int rid = o.optInt("id");
        TextView accept = UiKit.button(this, "同意", UiKit.ACCENT, 0xFFFFFFFF);
        accept.setTextSize(12.5f);
        UiKit.pad(accept, this, 12, 6, 12, 6);
        accept.setOnClickListener(v -> Api.respondRequest(rid, true, new Api.Cb() {
            @Override public void ok(JSONObject d) {
                Ui.toast(MainActivity.this, "已同意");
                refreshContacts();
            }
            @Override public void err(String c, String m) { Ui.toast(MainActivity.this, m); }
        }));
        row.addView(accept);
        return row;
    }

    // ------------------------------------------------------------ 我
    private TextView tvMyName, tvMyHandle;

    private String myNo() {
        String no = Api.me.optString("no", "");
        if (no.isEmpty()) {
            String num = Api.me.optString("number", "");
            if (num.startsWith("S")) no = num.substring(1);
            else no = num;
        }
        return no;
    }

    private void buildMe() {
        meView = UiKit.v(this);
        meView.setBackgroundColor(0xFF0E1013);
        UiKit.pad(meView, this, 0, 0, 0, 0);

        // 大头像卡片
        LinearLayout head = UiKit.h(this);
        head.setBackgroundColor(0xFF12151A);
        UiKit.pad(head, this, 20, 24, 20, 24);

        meAvatar = new android.widget.ImageView(this);
        int avSize = Ui.dp(this, 64);
        meAvatar.setLayoutParams(new LinearLayout.LayoutParams(avSize, avSize));
        Avatar.bind(this, meAvatar, Api.myId(), Api.myNick(),
                Api.me.optString("avatar"), 64);
        head.addView(meAvatar);

        LinearLayout col = UiKit.v(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 16), 0, 0, 0);
        col.setLayoutParams(lp);

        LinearLayout myNameRow = UiKit.h(this);
        tvMyName = UiKit.text(this, Api.myNick(), 21, 0xFFE8EAED, true);
        myNameRow.addView(tvMyName);
        if ("admin".equals(Api.me.optString("role")) || "service".equals(Api.me.optString("role"))) {
            LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp2.setMargins(Ui.dp(this, 8), 0, 0, 0);
            myNameRow.addView(UiKit.officialBadge(this), blp2);
        }
        col.addView(myNameRow);

        tvMyHandle = UiKit.text(this, "#" + myNo(),
                12, 0xFF8A9099, false);
        tvMyHandle.setPadding(0, Ui.dp(this, 4), 0, 0);
        col.addView(tvMyHandle);
        head.addView(col);

        android.widget.ImageView chev = UiKit.icon(this, R.drawable.ic_more, 18, 0xFF4A5058);
        head.addView(chev);
        meView.addView(head);

        meView.addView(UiKit.space(this, 10));

        // 功能列表
        LinearLayout list = UiKit.v(this);
        list.setBackgroundColor(0xFF12151A);
        meView.addView(list);

        meRow(list, "编辑资料", () -> startActivity(new Intent(this, ProfileActivity.class)));
        meRow(list, "设置", () -> startActivity(new Intent(this, SettingsActivity.class)));
        meRow(list, "通知设置", () -> {
            if (!Notifier.allowed(this)) {
                new AlertDialog.Builder(this)
                        .setTitle("消息通知")
                        .setMessage("当前未开启通知，别人发消息你不会收到提醒。")
                        .setPositiveButton("去开启", (d, w) -> Notifier.openSettings(this))
                        .setNegativeButton("取消", null)
                        .show();
            } else {
                Notifier.openSettings(this);
            }
        });
        meRow(list, "检查更新", () -> Updater.check(this, new Updater.Callback() {
            @Override public void found(String version) { Updater.prompt(MainActivity.this, version); }
            @Override public void none() { Ui.toast(MainActivity.this, "已经是最新版本"); }
        }));
        meRow(list, "帮助中心", () -> startActivity(new Intent(this, HelpActivity.class)));
        meRow(list, "我的收藏", this::showFavoritesDialog);
        meRow(list, "添加好友", () -> startActivity(new Intent(this, AddFriendActivity.class)));
        meRow(list, "新建群聊", () -> startActivity(new Intent(this, NewGroupActivity.class)));

        meView.addView(UiKit.space(this, 10));

        LinearLayout list2 = UiKit.v(this);
        list2.setBackgroundColor(0xFF12151A);
        meView.addView(list2);
        meRow(list2, "退出登录", () -> {
            new AlertDialog.Builder(this)
                    .setTitle("退出登录")
                    .setMessage("确定要退出当前账号吗？")
                    .setPositiveButton("退出", (d, w) -> {
                        Api.logoutRemote();
                        Api.logout(this);
                        startActivity(new Intent(this, LoginActivity.class));
                        finish();
                    })
                    .setNegativeButton("取消", null)
                    .show();
        }, 0xFFD93025);
    }

    private void meRow(LinearLayout parent, String label, Runnable action) {
        meRow(parent, label, action, 0xFFE8EAED);
    }

    private void meRow(LinearLayout parent, String label, Runnable action, int color) {
        LinearLayout row = UiKit.h(this);
        UiKit.pad(row, this, 20, 16, 20, 16);
        TextView t = UiKit.text(this, label, 15.5f, color, false);
        row.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        android.widget.ImageView chev = UiKit.icon(this, R.drawable.ic_back, 16, 0xFF3C424B);
        chev.setRotation(180f);
        row.addView(chev);
        row.setOnClickListener(v -> action.run());
        parent.addView(row);

        View line = new View(this);
        line.setBackgroundColor(0xFF1C2027);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        llp.setMargins(Ui.dp(this, 20), 0, 0, 0);
        parent.addView(line, llp);
    }

    private void showFavoritesDialog() {
        Api.favorites(new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                if (a.length() == 0) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("我的收藏").setMessage("还没有收藏的消息")
                            .setPositiveButton("知道了", null).show();
                    return;
                }
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o == null) continue;
                    String t = o.optString("type");
                    String content = o.optString("content");
                    String label = "text".equals(t) ? content
                            : "image".equals(t) ? "[图片]"
                            : "sticker".equals(t) ? "[表情]"
                            : "file".equals(t) ? "[文件] " + content : "[消息]";
                    sb.append("· ").append(label).append("\n");
                }
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("我的收藏（" + a.length() + "）")
                        .setMessage(sb.toString())
                        .setPositiveButton("知道了", null).show();
            }
            @Override public void err(String c, String m) { Ui.toast(MainActivity.this, m); }
        });
    }

    private void refreshMe() {
        Api.me(new Api.Cb() {
            @Override public void ok(JSONObject d) {
                Api.me = d;
                Api.save(MainActivity.this);
                if (tvMyName != null) {
                    tvMyName.setText(Api.myNick());
                    tvMyHandle.setText("#" + myNo());
                }
                if (meAvatar != null) {
                    Avatar.bind(MainActivity.this, meAvatar, Api.myId(), Api.myNick(),
                            d.optString("avatar"), 64);
                }
                if (headerAvatar != null) {
                    Avatar.bind(MainActivity.this, headerAvatar, Api.myId(), Api.myNick(),
                            d.optString("avatar"), 40);
                }
            }
            @Override public void err(String c, String m) {}
        });
    }

    private TextView bigButton(String label, Runnable r) {
        TextView b = UiKit.button(this, label, UiKit.CARD, UiKit.TEXT);
        b.setGravity(Gravity.CENTER_VERTICAL);
        UiKit.pad(b, this, 16, 14, 16, 14);
        b.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        b.setOnClickListener(v -> r.run());
        return b;
    }


    private android.content.SharedPreferences chatPrefs() {
        return getSharedPreferences("chat_prefs", MODE_PRIVATE);
    }

    private void showChatMenu(Models.Chat c) {
        android.content.SharedPreferences sp = chatPrefs();
        boolean pinned = sp.getBoolean("pin_" + c.id, false);
        boolean muted = sp.getBoolean("mute_" + c.id, false);

        String[] items = {
                pinned ? "取消置顶" : "置顶会话",
                muted ? "取消免打扰" : "消息免打扰",
                "删除会话"
        };
        new AlertDialog.Builder(this)
                .setTitle(c.title)
                .setItems(items, (d, i) -> {
                    if (i == 0) {
                        sp.edit().putBoolean("pin_" + c.id, !pinned).apply();
                        loadChats();
                    } else if (i == 1) {
                        sp.edit().putBoolean("mute_" + c.id, !muted).apply();
                        loadChats();
                    } else {
                        new AlertDialog.Builder(this)
                                .setTitle("删除会话")
                                .setMessage("只会从本机移除，不影响对方")
                                .setPositiveButton("删除", (dd, w) -> {
                                    sp.edit().putBoolean("hide_" + c.id, true).apply();
                                    loadChats();
                                })
                                .setNegativeButton("取消", null)
                                .show();
                    }
                })
                .show();
    }

    private void showMenu() {
        String[] items = {"扫一扫", "添加好友", "新建群聊", "刷新列表"};
        new AlertDialog.Builder(this)
                .setTitle("更多")
                .setItems(items, (d, i) -> {
                    if (i == 0) showScan();
                    else if (i == 1) startActivity(new Intent(this, AddFriendActivity.class));
                    else if (i == 2) startActivity(new Intent(this, NewGroupActivity.class));
                    else { loadChats(); loadFriends(); }
                }).show();
    }

    private void showScan() {
        new AlertDialog.Builder(this)
                .setTitle("扫一扫")
                .setMessage("扫一扫正在开发中。\n\n目前可以这样加人：\n"
                        + "· 点「添加好友」，输入对方的名字或 #号\n"
                        + "· 对方同意后即可聊天")
                .setPositiveButton("去添加好友",
                        (d, w) -> startActivity(new Intent(this, AddFriendActivity.class)))
                .setNegativeButton("取消", null)
                .show();
    }

    private void showAddAccount() {
        if (!Api.isAdmin()) {
            new AlertDialog.Builder(this)
                    .setTitle("添加账号")
                    .setMessage("账号由管理员开通。\n\n请联系管理员提供昵称和密码，"
                            + "开通后即可登录。")
                    .setPositiveButton("知道了", null)
                    .show();
            return;
        }
        final android.widget.EditText u = new android.widget.EditText(this);
        u.setHint("昵称（4-12 位）");
        final android.widget.EditText p = new android.widget.EditText(this);
        p.setHint("密码（≥6 位）");
        final android.widget.EditText n = new android.widget.EditText(this);
        n.setHint("昵称（可留空）");

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        box.addView(u);
        box.addView(p);
        box.addView(n);

        new AlertDialog.Builder(this)
                .setTitle("添加账号")
                .setView(box)
                .setPositiveButton("创建", (d, w) -> {
                    String user = u.getText().toString().trim();
                    String pass = p.getText().toString().trim();
                    String nick = n.getText().toString().trim();
                    if (user.isEmpty() || pass.isEmpty()) {
                        Ui.toast(this, "昵称和密码必填");
                        return;
                    }
                    Api.adminCreateUser(user, pass, nick.isEmpty() ? user : nick, new Api.Cb() {
                        @Override public void ok(JSONObject r) {
                            Ui.toast(MainActivity.this, "已创建 " + r.optString("username")
                                    + "  #" + r.optString("no"));
                        }
                        @Override public void err(String c, String m) {
                            Ui.toast(MainActivity.this, m);
                        }
                    });
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private boolean resumeChecked = false;

    @Override protected void onResume() {
        super.onResume();
        running = true;
        if (!resumeChecked) { resumeChecked = true; }
        else if (!Notifier.allowed(this)) { Notifier.requestPermission(this); }
        checkNotices();
        if (!getSharedPreferences("me_no", MODE_PRIVATE).getBoolean("shown", false)) {
            new AlertDialog.Builder(this)
                    .setTitle("你的 TiuTiu号")
                    .setMessage("#" + myNo() + "\n\n这是登录用的号码，请记好。")
                    .setPositiveButton("记住了", (d, w) -> getSharedPreferences("me_no", MODE_PRIVATE)
                            .edit().putBoolean("shown", true).apply())
                    .setCancelable(false)
                    .show();
        }
        Updater.check(this, new Updater.Callback() {
            @Override public void found(String version) {
                pendingUpdate = version;
                Updater.prompt(MainActivity.this, version);
            }
            @Override public void none() { pendingUpdate = ""; }
        });
        poll.post(pollTask);
        if (tab == 0) loadChats();
        else if (tab == 1) loadFriends();
    }

    @Override protected void onPause() {
        super.onPause();
        running = false;
        poll.removeCallbacks(pollTask);
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        Notifier.onPermissionResult(this, code, results);
    }
}
