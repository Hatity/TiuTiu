package org.natity.chat;

import android.app.Activity;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

/** 编辑资料 */
public class ProfileActivity extends Activity {

    private EditText nick;
    private EditText base;

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        LinearLayout root = UiKit.v(this);
        root.setBackgroundColor(UiKit.BG);

        TextView back = UiKit.text(this, "‹", 30, UiKit.ACCENT, false);
        UiKit.pad(back, this, 10, 0, 10, 4);
        back.setOnClickListener(v -> finish());
        root.addView(UiKit.topBar(this, "编辑资料", back, null));
        root.addView(UiKit.divider(this));

        LinearLayout body = UiKit.v(this);
        UiKit.pad(body, this, 16, 20, 16, 16);

        body.addView(UiKit.avatar(this, Api.myNick(), Api.myId(), 72));
        body.addView(UiKit.space(this, 16));
        body.addView(UiKit.text(this, "昵称", 14, UiKit.TEXT, true));
        body.addView(UiKit.space(this, 6));
        nick = UiKit.edit(this, "输入昵称");
        nick.setText(Api.me.optString("nickname"));
        body.addView(nick);

        body.addView(UiKit.space(this, 14));
        body.addView(UiKit.text(this, "服务器地址", 14, UiKit.TEXT, true));
        body.addView(UiKit.space(this, 6));
        base = UiKit.edit(this, "https://natity.org");
        base.setText(Api.BASE);
        body.addView(base);
        body.addView(UiKit.space(this, 6));
        body.addView(UiKit.small(this, "默认 https://natity.org，改完需要重新登录"));

        body.addView(UiKit.space(this, 20));
        TextView save = UiKit.primary(this, "保存");
        save.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));
        body.addView(save);

        body.addView(UiKit.space(this, 24));
        body.addView(UiKit.text(this, "关于", 14, UiKit.TEXT, true));
        body.addView(UiKit.space(this, 6));
        body.addView(UiKit.small(this, "TiuTiu 1.0.0 · 轻量级即时通讯客户端"));
        body.addView(UiKit.small(this, "服务端：natity.org · 纯文字/图片/表情/文件"));

        root.addView(body);
        setContentView(root);

        save.setOnClickListener(v -> {
            String newBase = base.getText().toString().trim();
            if (!newBase.isEmpty() && !newBase.equals(Api.BASE)) {
                if (!newBase.startsWith("http")) newBase = "https://" + newBase;
                Api.BASE = newBase;
                Api.save(this);
                Ui.toast(this, "服务器地址已保存，请重新登录");
                Api.logout(this);
                finish();
                return;
            }
            JSONObject patch = new JSONObject();
            try { patch.put("nickname", nick.getText().toString().trim()); } catch (Exception ignored) {}
            Api.updateMe(patch, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    Api.me = d;
                    Api.save(ProfileActivity.this);
                    Ui.toast(ProfileActivity.this, "已保存");
                    finish();
                }
                @Override public void err(String c, String m) { Ui.toast(ProfileActivity.this, m); }
            });
        });
    }
}
