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
    private ListView chatList, friendList;
    private ChatListAdapter chatAdapter;
    private FriendAdapter friendAdapter;
    private LinearLayout meView;
    private int tab = 0;

    private final Handler poll = new Handler(Looper.getMainLooper());
    private boolean running = true;
    private final Runnable pollTask = new Runnable() {
        @Override public void run() {
            if (!running) return;
            if (tab == 0) loadChats();
            poll.postDelayed(this, 4000);
        }
    };

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        Api.load(this);
        ImageLoader.init(this);
        if (Api.token.isEmpty()) { finish(); return; }

        LinearLayout root = UiKit.v(this);
        root.setBackgroundColor(UiKit.BG);

        TextView plus = UiKit.text(this, "＋", 24, UiKit.ACCENT, true);
        UiKit.pad(plus, this, 8, 0, 8, 0);
        plus.setOnClickListener(v -> showMenu());
        root.addView(UiKit.topBar(this, "TiuTiu", null, plus));
        root.addView(UiKit.divider(this));

        content = new FrameLayout(this);
        content.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(content);

        root.addView(UiKit.divider(this));
        LinearLayout tabbar = UiKit.h(this);
        tabbar.setBackgroundColor(UiKit.CARD);
        tabChats = navItem("消息");
        tabFriends = navItem("通讯录");
        tabMe = navItem("我");
        tabbar.addView(tabChats, new LinearLayout.LayoutParams(0, Ui.dp(this, 54), 1f));
        tabbar.addView(tabFriends, new LinearLayout.LayoutParams(0, Ui.dp(this, 54), 1f));
        tabbar.addView(tabMe, new LinearLayout.LayoutParams(0, Ui.dp(this, 54), 1f));
        root.addView(tabbar);
        setContentView(root);

        tabChats.setOnClickListener(v -> switchTab(0));
        tabFriends.setOnClickListener(v -> switchTab(1));
        tabMe.setOnClickListener(v -> switchTab(2));

        buildChats();
        buildFriends();
        buildMe();
        switchTab(0);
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

    private TextView navItem(String label) {
        TextView t = UiKit.text(this, label, 13, UiKit.SUB, true);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void switchTab(int i) {
        tab = i;
        content.removeAllViews();
        TextView[] items = {tabChats, tabFriends, tabMe};
        for (int k = 0; k < 3; k++) items[k].setTextColor(k == i ? UiKit.ACCENT : UiKit.SUB);
        if (i == 0) { content.addView(chatList); loadChats(); }
        else if (i == 1) { content.addView(friendList); loadFriends(); }
        else { content.addView(meView); refreshMe(); }
    }

    // ------------------------------------------------------------ 消息
    private void buildChats() {
        chatAdapter = new ChatListAdapter(this);
        chatList = new ListView(this);
        chatList.setDividerHeight(0);
        chatList.setAdapter(chatAdapter);
        chatList.setOnItemClickListener((p, v, pos, id) -> {
            Models.Chat c = (Models.Chat) chatAdapter.getItem(pos);
            ChatActivity.open(this, c.id, c.title, c.type.equals("group"));
        });
    }

    private void loadChats() {
        Api.chats(new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                List<Models.Chat> list = Models.Chat.parseList(a);
                chatAdapter.setData(list);
            }
            @Override public void err(String c, String m) {
                Ui.toast(MainActivity.this, m);
            }
        });
    }

    // ------------------------------------------------------------ 通讯录
    private void buildFriends() {
        friendAdapter = new FriendAdapter(this);
        friendList = new ListView(this);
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

    // ------------------------------------------------------------ 我
    private TextView tvMyName, tvMyHandle;

    private void buildMe() {
        meView = UiKit.v(this);
        meView.setBackgroundColor(UiKit.BG);
        UiKit.pad(meView, this, 16, 20, 16, 0);

        LinearLayout card = UiKit.h(this);
        card.setBackground(Ui.roundStroke(UiKit.CARD, UiKit.LINE, Ui.dp(this, 14), Ui.dp(this, 1)));
        UiKit.pad(card, this, 16, 16, 16, 16);
        card.addView(UiKit.avatar(this, Api.myNick(), Api.myId(), 60));
        LinearLayout col = UiKit.v(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 14), 0, 0, 0);
        col.setLayoutParams(lp);
        tvMyName = UiKit.text(this, Api.myNick(), 20, UiKit.TEXT, true);
        tvMyHandle = UiKit.small(this, "@" + Api.me.optString("username"));
        col.addView(tvMyName);
        col.addView(tvMyHandle);
        card.addView(col);
        meView.addView(card);

        meView.addView(UiKit.space(this, 16));
        meView.addView(bigButton("编辑资料", () -> startActivity(new Intent(this, ProfileActivity.class))));
        meView.addView(UiKit.space(this, 10));
        meView.addView(bigButton("添加好友", () -> startActivity(new Intent(this, AddFriendActivity.class))));
        meView.addView(UiKit.space(this, 10));
        meView.addView(bigButton("新建群聊", () -> startActivity(new Intent(this, NewGroupActivity.class))));
        meView.addView(UiKit.space(this, 10));
        meView.addView(bigButton("退出登录", () -> {
            Api.logoutRemote();
            Api.logout(this);
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        }));
    }

    private void refreshMe() {
        Api.me(new Api.Cb() {
            @Override public void ok(JSONObject d) {
                Api.me = d;
                Api.save(MainActivity.this);
                if (tvMyName != null) {
                    tvMyName.setText(Api.myNick());
                    tvMyHandle.setText("@" + d.optString("username"));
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

    private void showMenu() {
        new AlertDialog.Builder(this)
                .setItems(new String[]{"添加好友", "新建群聊", "刷新列表"}, (d, i) -> {
                    if (i == 0) startActivity(new Intent(this, AddFriendActivity.class));
                    else if (i == 1) startActivity(new Intent(this, NewGroupActivity.class));
                    else { loadChats(); loadFriends(); }
                }).show();
    }

    @Override protected void onResume() {
        super.onResume();
        running = true;
        poll.post(pollTask);
        if (tab == 0) loadChats();
        else if (tab == 1) loadFriends();
    }

    @Override protected void onPause() {
        super.onPause();
        running = false;
        poll.removeCallbacks(pollTask);
    }
}
