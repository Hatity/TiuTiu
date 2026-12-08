package org.natity.chat;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

/** 登录 / 注册 */
public class LoginActivity extends Activity {

    private boolean registerMode = false;
    private EditText etUser, etPass, etNick;
    private TextView btnMain, tvSwitch, tvError;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        Api.load(this);
        ImageLoader.init(this);
        if (!Api.token.isEmpty()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.BG);

        LinearLayout root = UiKit.v(this);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        UiKit.pad(root, this, 0, 64, 0, 32);

        TextView logo = UiKit.text(this, "Natity", 40, UiKit.ACCENT, true);
        logo.setGravity(Gravity.CENTER);
        root.addView(logo);

        TextView slogan = UiKit.text(this, "轻一点，聊得近一点", 14, UiKit.SUB, false);
        slogan.setGravity(Gravity.CENTER);
        UiKit.pad(slogan, this, 0, 6, 0, 28);
        root.addView(slogan);

        LinearLayout card = UiKit.v(this);
        card.setBackground(Ui.roundStroke(UiKit.CARD, UiKit.LINE, Ui.dp(this, 16), Ui.dp(this, 1)));
        UiKit.pad(card, this, 18, 18, 18, 18);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        int m = Ui.dp(this, 24);
        clp.setMargins(m, 0, m, 0);
        card.setLayoutParams(clp);

        etUser = UiKit.edit(this, "用户名");
        etUser.setInputType(InputType.TYPE_CLASS_TEXT);
        card.addView(etUser);
        card.addView(UiKit.space(this, 10));

        etPass = UiKit.edit(this, "密码（至少 6 位）");
        etPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        card.addView(etPass);
        card.addView(UiKit.space(this, 10));

        etNick = UiKit.edit(this, "昵称（注册用）");
        etNick.setVisibility(View.GONE);
        card.addView(etNick);
        card.addView(UiKit.space(this, 10));

        tvError = UiKit.text(this, "", 13, 0xFFD93025, false);
        tvError.setVisibility(View.GONE);
        card.addView(tvError);
        card.addView(UiKit.space(this, 12));

        btnMain = UiKit.primary(this, "登 录");
        btnMain.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));
        card.addView(btnMain);
        card.addView(UiKit.space(this, 10));

        tvSwitch = UiKit.ghost(this, "没有账号？注册一个");
        tvSwitch.setGravity(Gravity.CENTER);
        tvSwitch.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 40)));
        card.addView(tvSwitch);

        root.addView(card);

        TextView tip = UiKit.text(this, "账号仅用于本服务器 · 不绑定手机号", 12, UiKit.SUB, false);
        tip.setGravity(Gravity.CENTER);
        UiKit.pad(tip, this, 0, 20, 0, 0);
        root.addView(tip);

        sv.addView(root);
        setContentView(sv);

        btnMain.setOnClickListener(v -> submit());
        tvSwitch.setOnClickListener(v -> {
            registerMode = !registerMode;
            etNick.setVisibility(registerMode ? View.VISIBLE : View.GONE);
            btnMain.setText(registerMode ? "注 册" : "登 录");
            tvSwitch.setText(registerMode ? "已有账号？去登录" : "没有账号？注册一个");
            tvError.setVisibility(View.GONE);
        });
    }

    private void submit() {
        String u = etUser.getText().toString().trim();
        String p = etPass.getText().toString();
        String nick = etNick.getText().toString().trim();
        if (u.length() < 3) { showErr("用户名至少 3 位"); return; }
        if (p.length() < 6) { showErr("密码至少 6 位"); return; }
        btnMain.setEnabled(false);
        btnMain.setText("请稍候…");
        Api.Cb cb = new Api.Cb() {
            @Override public void ok(JSONObject data) {
                Api.token = data.optString("token");
                Api.me = data.optJSONObject("user");
                Api.save(LoginActivity.this);
                startActivity(new Intent(LoginActivity.this, MainActivity.class));
                finish();
            }
            @Override public void err(String code, String msg) {
                btnMain.setEnabled(true);
                btnMain.setText(registerMode ? "注 册" : "登 录");
                showErr(msg);
            }
        };
        if (registerMode) Api.register(u, p, nick.isEmpty() ? u : nick, cb);
        else Api.login(u, p, cb);
    }

    private void showErr(String m) {
        tvError.setText(m);
        tvError.setVisibility(View.VISIBLE);
    }
}
