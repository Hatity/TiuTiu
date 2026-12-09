package org.natity.chat;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 添加好友：搜索 + 待处理申请 */
public class AddFriendActivity extends Activity {

    private EditText search;
    private ListView resultList;
    private UserAdapter userAdapter;
    private LinearLayout requestsBox;

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        LinearLayout root = UiKit.v(this);
        root.setBackgroundColor(UiKit.BG);

        TextView back = UiKit.text(this, "‹", 30, UiKit.ACCENT, false);
        UiKit.pad(back, this, 10, 0, 10, 4);
        back.setOnClickListener(v -> finish());
        root.addView(UiKit.topBar(this, "添加好友", back, null));
        root.addView(UiKit.divider(this));

        ScrollView sv = new ScrollView(this);
        LinearLayout body = UiKit.v(this);
        UiKit.pad(body, this, 14, 14, 14, 14);

        requestsBox = UiKit.v(this);
        body.addView(requestsBox);

        LinearLayout row = UiKit.h(this);
        search = UiKit.edit(this, "搜索昵称或 TiuTiu号");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(search, lp);
        TextView go = UiKit.primary(this, "搜索");
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.setMargins(Ui.dp(this, 8), 0, 0, 0);
        row.addView(go, gp);
        body.addView(row);
        body.addView(UiKit.space(this, 12));

        resultList = new ListView(this);
        resultList.setDividerHeight(0);
        userAdapter = new UserAdapter(this, false, null);
        resultList.setAdapter(userAdapter);
        body.addView(resultList, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 380)));

        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        go.setOnClickListener(v -> doSearch());
        search.setOnEditorActionListener((v, a, e) -> { doSearch(); return true; });

        loadRequests();
    }

    private void doSearch() {
        String q = search.getText().toString().trim();
        if (q.isEmpty()) return;
        Api.searchUsers(q, new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                userAdapter.setData(Models.User.parseList(a));
                if (a.length() == 0) Ui.toast(AddFriendActivity.this, "没有找到用户");
            }
            @Override public void err(String c, String m) { Ui.toast(AddFriendActivity.this, m); }
        });
    }

    private void loadRequests() {
        Api.friendRequests(new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                requestsBox.removeAllViews();
                if (a.length() == 0) return;
                requestsBox.addView(UiKit.text(AddFriendActivity.this,
                        "新的好友申请", 14, UiKit.TEXT, true));
                requestsBox.addView(UiKit.space(AddFriendActivity.this, 6));
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o == null) continue;
                    requestsBox.addView(requestRow(Models.Req.parse(o)));
                }
                requestsBox.addView(UiKit.space(AddFriendActivity.this, 14));
            }
            @Override public void err(String c, String m) {}
        });
    }

    private View requestRow(Models.Req r) {
        LinearLayout row = UiKit.h(this);
        row.setBackground(Ui.roundStroke(UiKit.CARD, UiKit.LINE, Ui.dp(this, 12), Ui.dp(this, 1)));
        UiKit.pad(row, this, 12, 10, 12, 10);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(UiKit.avatar(this, r.from == null ? "?" : r.from.nickname,
                r.from == null ? 0 : r.from.id, 40));
        LinearLayout col = UiKit.v(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 10), 0, 0, 0);
        col.setLayoutParams(lp);
        col.addView(UiKit.title(this, r.from == null ? "未知" : r.from.nickname));
        col.addView(UiKit.small(this, r.note.isEmpty() ? "请求加你为好友" : r.note));
        row.addView(col);

        TextView ok = UiKit.primary(this, "同意");
        ok.setTextSize(13);
        UiKit.pad(ok, this, 12, 6, 12, 6);
        row.addView(ok);
        TextView no = UiKit.ghost(this, "拒绝");
        no.setTextSize(13);
        UiKit.pad(no, this, 8, 6, 8, 6);
        row.addView(no);

        ok.setOnClickListener(v -> respond(r, true));
        no.setOnClickListener(v -> respond(r, false));
        return row;
    }

    private void respond(Models.Req r, boolean accept) {
        Api.respondRequest(r.id, accept, new Api.Cb() {
            @Override public void ok(JSONObject d) {
                Ui.toast(AddFriendActivity.this, accept ? "已添加" : "已拒绝");
                loadRequests();
            }
            @Override public void err(String c, String m) { Ui.toast(AddFriendActivity.this, m); }
        });
    }
}
