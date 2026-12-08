package org.natity.chat;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 新建群聊：填群名 + 勾好友 */
public class NewGroupActivity extends Activity {

    private EditText title;
    private UserAdapter adapter;
    private final Set<Integer> picked = new LinkedHashSet<>();

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        LinearLayout root = UiKit.v(this);
        root.setBackgroundColor(UiKit.BG);

        TextView back = UiKit.text(this, "‹", 30, UiKit.ACCENT, false);
        UiKit.pad(back, this, 10, 0, 10, 4);
        back.setOnClickListener(v -> finish());
        root.addView(UiKit.topBar(this, "新建群聊", back, null));
        root.addView(UiKit.divider(this));

        LinearLayout body = UiKit.v(this);
        UiKit.pad(body, this, 14, 14, 14, 0);
        title = UiKit.edit(this, "群名称");
        body.addView(title);
        body.addView(UiKit.space(this, 12));

        ListView list = new ListView(this);
        list.setDividerHeight(0);
        adapter = new UserAdapter(this, true, null);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            Models.User u = (Models.User) adapter.getItem(pos);
            if (!picked.add(u.id)) picked.remove(u.id);
            Ui.toast(this, "已选 " + picked.size() + " 人");
        });
        body.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView create = UiKit.primary(this, "创建群聊");
        create.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
        cp.setMargins(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 16));
        create.setLayoutParams(cp);
        body.addView(create);

        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        create.setOnClickListener(v -> createGroup());
        loadFriends();
    }

    private void loadFriends() {
        Api.friends(new Api.ArrCb() {
            @Override public void ok(JSONArray a) {
                adapter.setData(Models.User.parseList(a));
            }
            @Override public void err(String c, String m) { Ui.toast(NewGroupActivity.this, m); }
        });
    }

    private void createGroup() {
        String t = title.getText().toString().trim();
        if (t.isEmpty()) { Ui.toast(this, "请填写群名称"); return; }
        if (picked.isEmpty()) { Ui.toast(this, "至少选一位好友"); return; }
        JSONArray arr = new JSONArray();
        for (Integer id : picked) arr.put(id);
        Api.groupChat(t, arr, new Api.Cb() {
            @Override public void ok(JSONObject d) {
                Models.Chat c = Models.Chat.parse(d);
                Ui.ui(() -> {
                    ChatActivity.open(NewGroupActivity.this, c.id, c.title, true);
                    finish();
                });
            }
            @Override public void err(String c, String m) { Ui.toast(NewGroupActivity.this, m); }
        });
    }
}
