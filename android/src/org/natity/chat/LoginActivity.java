package org.natity.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

/** 登录页：昵称 + 密码 登录 */
public class LoginActivity extends Activity {

    private EditText etUser, etPass;
    private Button btnLogin;
    private TextView tvError;
    private CheckBox cbAgree;
    private SharedPreferences sp;

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        Api.load(this);
        ImageLoader.init(this);
        sp = getSharedPreferences("login", MODE_PRIVATE);

        if (!Api.token.isEmpty()) {
            boolean needProfile = Api.me.optInt("profile_done", 1) == 0;
            Class<?> next = AdminBuild.ADMIN ? AdminPanelActivity.class
                    : (needProfile ? SetupProfileActivity.class : MainActivity.class);
            startActivity(new Intent(this, next));
            finish();
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0E1013);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(26), dp(56), dp(26), dp(24));

        // -------- 顶部 Logo --------
        ImageView logo = new ImageView(this);
        int logoSize = dp(84);
        logo.setLayoutParams(new LinearLayout.LayoutParams(logoSize, logoSize));
        logo.setImageBitmap(logoBitmap(logoSize));
        root.addView(logo);

        TextView appName = new TextView(this);
        appName.setText("TiuTiu");
        appName.setTextSize(26);
        appName.setTypeface(null, 1);
        appName.setTextColor(0xFFE8EAED);
        appName.setGravity(Gravity.CENTER);
        appName.setPadding(0, dp(14), 0, dp(4));
        root.addView(appName);

        TextView slogan = new TextView(this);
        slogan.setText("轻一点，聊得近一点");
        slogan.setTextSize(13);
        slogan.setTextColor(0xFF8A9099);
        slogan.setGravity(Gravity.CENTER);
        slogan.setPadding(0, 0, 0, dp(26));
        root.addView(slogan);

        // -------- 输入卡片 --------
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(0xFF171A1F, dp(16), 0xFF262B33, dp(1)));
        card.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        card.setLayoutParams(cardLp);

        etUser = inputRow(card, "TiuTiu号", InputType.TYPE_CLASS_TEXT);
        etUser.setText(sp.getString("user", ""));

        View divider = new View(this);
        divider.setBackgroundColor(0xFF23272E);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        dlp.setMargins(dp(16), 0, dp(16), 0);
        card.addView(divider, dlp);

        etPass = inputRow(card, "密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        root.addView(card);

        // 错误提示
        tvError = new TextView(this);
        tvError.setTextSize(12.5f);
        tvError.setTextColor(0xFFD93025);
        tvError.setPadding(dp(6), dp(10), dp(6), 0);
        tvError.setVisibility(View.GONE);
        root.addView(tvError);

        // -------- 登录按钮 --------
        btnLogin = new Button(this);
        btnLogin.setText("登 录");
        btnLogin.setTextSize(16);
        btnLogin.setTextColor(Color.WHITE);
        btnLogin.setAllCaps(false);
        btnLogin.setStateListAnimator(null);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF3B8CF7, 0xFF0A6FF0});
        bg.setCornerRadius(dp(12));
        btnLogin.setBackground(bg);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        blp.setMargins(0, dp(18), 0, 0);
        root.addView(btnLogin, blp);

        // -------- 注册 / 忘记密码 --------
        LinearLayout links = new LinearLayout(this);
        links.setOrientation(LinearLayout.HORIZONTAL);
        links.setPadding(0, dp(16), 0, 0);

        TextView tvEmail = link("邮箱验证码登录");
        tvEmail.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.setMargins(0, dp(4), 0, dp(8));
        root.addView(tvEmail, elp);
        tvEmail.setOnClickListener(v -> showEmailLogin());

        TextView tvRegister = link("注册账号");
        TextView tvForgot = link("忘记密码");
        links.addView(tvRegister, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvForgot.setGravity(Gravity.END);
        links.addView(tvForgot, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(links);

        // -------- 协议 --------
        LinearLayout agreeRow = new LinearLayout(this);
        agreeRow.setOrientation(LinearLayout.HORIZONTAL);
        agreeRow.setGravity(Gravity.CENTER_VERTICAL);
        agreeRow.setPadding(0, dp(40), 0, 0);

        cbAgree = new CheckBox(this);
        cbAgree.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF0A84FF));
        agreeRow.addView(cbAgree);

        TextView agreeText = new TextView(this);
        android.text.SpannableString agree = new android.text.SpannableString(
                "我已阅读并同意《用户协议》和《隐私政策》");
        int s1 = agree.toString().indexOf("《用户协议》");
        int s2 = agree.toString().indexOf("《隐私政策》");
        agree.setSpan(new android.text.style.ClickableSpan() {
            @Override public void onClick(android.view.View w) { showAgreement(); }
            @Override public void updateDrawState(android.text.TextPaint ds) {
                ds.setColor(0xFF0A84FF);
                ds.setUnderlineText(false);
            }
        }, s1, s1 + 6, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        agree.setSpan(new android.text.style.ClickableSpan() {
            @Override public void onClick(android.view.View w) { showPrivacy(); }
            @Override public void updateDrawState(android.text.TextPaint ds) {
                ds.setColor(0xFF0A84FF);
                ds.setUnderlineText(false);
            }
        }, s2, s2 + 6, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        agreeText.setText(agree);
        agreeText.setTextSize(11.5f);
        agreeText.setTextColor(0xFF8A9099);
        agreeText.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        agreeText.setHighlightColor(0x00000000);
        agreeRow.addView(agreeText);
        root.addView(agreeRow);

        TextView tip = new TextView(this);
        tip.setText("账号由管理员开通，如需注册请联系管理员");
        tip.setTextSize(11);
        tip.setTextColor(0xFFB0B5BD);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, dp(6), 0, 0);
        root.addView(tip);

        setContentView(root);

        btnLogin.setOnClickListener(v -> doLogin());
        tvRegister.setOnClickListener(v -> showRegister());

        tvForgot.setOnClickListener(v -> showReset());

        agreeText.setOnClickListener(v -> showInfo("用户协议与隐私政策",
                "TiuTiu 仅用于个人之间的即时通讯。\n\n"
                        + "· 客户端不上传通讯录、短信和通话记录\n"
                        + "· 消息与文件存储在本服务自建服务器上\n"
                        + "· 请勿发送违法违规内容\n\n"
                        + "继续登录即表示你同意上述约定。"));
    }

    // ---------------------------------------------------------------- 登录

    private void doLogin() {
        String user = etUser.getText().toString().trim();
        String pass = etPass.getText().toString().trim();

        if (user.isEmpty()) { showError("请输入名字或 #号"); return; }
        if (pass.isEmpty()) { showError("请输入密码"); return; }
        if (!cbAgree.isChecked()) { showError("请先阅读并同意用户协议"); return; }
        showError(null);

        btnLogin.setEnabled(false);
        btnLogin.setText("登录中…");

        Api.login(user, pass, new Api.Cb() {
            @Override public void ok(JSONObject data) {
                sp.edit().putString("user", user).apply();
                Api.token = data.optString("token");
                JSONObject u = data.optJSONObject("user");
                Api.me = (u == null) ? new JSONObject() : u;
                Api.save(LoginActivity.this);
                boolean needProfile = Api.me.optInt("profile_done", 1) == 0;
                boolean firstRun = !getSharedPreferences("onboard", MODE_PRIVATE)
                        .getBoolean("seen", false);
                Class<?> next = AdminBuild.ADMIN ? AdminPanelActivity.class
                        : (firstRun ? OnboardingActivity.class
                           : (needProfile ? SetupProfileActivity.class : MainActivity.class));
                startActivity(new Intent(LoginActivity.this, next));
                finish();
            }
            @Override public void err(String code, String msg) {
                btnLogin.setEnabled(true);
                btnLogin.setText("登 录");
                showError(mapError(code, msg));
            }
        });
    }

    private String mapError(String code, String msg) {
        if ("BAD_CREDENTIALS".equals(code)) return "名字或密码不正确";
        if ("TOO_MANY".equals(code)) return "尝试太频繁，请稍后再试";
        if ("NETWORK".equals(code)) return "连不上服务器，请检查网络";
        return msg == null || msg.isEmpty() ? "登录失败，请重试" : msg;
    }

    private void showError(String msg) {
        if (msg == null) {
            tvError.setVisibility(View.GONE);
        } else {
            tvError.setText(msg);
            tvError.setVisibility(View.VISIBLE);
        }
    }


    private void showAgreement() {
        new AlertDialog.Builder(this)
                .setTitle("用户协议")
                .setMessage("TiuTiu 用户协议\n\n"
                        + "1. 服务说明\n"
                        + "TiuTiu 是一款即时通讯工具，提供单聊、群聊、"
                        + "好友、图片、表情与文件传输功能。\n\n"
                        + "2. 账号\n"
                        + "账号由管理员开通。你应妥善保管账号与密码，"
                        + "因保管不当造成的损失由你自行承担。\n\n"
                        + "3. 使用规范\n"
                        + "禁止发布违法违规、色情低俗、辱骂攻击、垃圾广告等内容。"
                        + "违规内容可能被撤回，账号可能被禁言或封禁。\n\n"
                        + "4. 内容归属\n"
                        + "你发送的消息与文件归你所有。为提供服务，"
                        + "这些内容会存储在本服务所用的服务器上。\n\n"
                        + "5. 服务变更\n"
                        + "我们可能调整功能或停止服务，会尽量提前通知。\n\n"
                        + "6. 免责\n"
                        + "因网络故障、设备问题导致的消息延迟或丢失，"
                        + "我们会尽力修复，但不承担赔偿责任。")
                .setPositiveButton("我知道了", null)
                .show();
    }

    private void showPrivacy() {
        new AlertDialog.Builder(this)
                .setTitle("隐私政策")
                .setMessage("TiuTiu 隐私政策\n\n"
                        + "1. 我们收集什么\n"
                        + "· 注册信息：名字、头像\n"
                        + "· 使用数据：你发送的消息、图片、文件\n"
                        + "· 设备信息：仅记录登录时间，不采集设备标识\n\n"
                        + "2. 我们不收集什么\n"
                        + "· 不读取通讯录、短信、通话记录\n"
                        + "· 不采集位置信息\n"
                        + "· 不含广告与统计 SDK\n\n"
                        + "3. 数据存储\n"
                        + "数据存储在本服务自建服务器上，不经过第三方平台。\n\n"
                        + "4. 数据安全\n"
                        + "密码使用 PBKDF2-SHA256 加盐存储，"
                        + "传输使用 HTTPS 加密。\n\n"
                        + "5. 你的权利\n"
                        + "你可以随时修改名字与头像；"
                        + "可以要求管理员删除账号及相关数据。\n\n"
                        + "6. 联系我们\n"
                        + "有任何疑问可在 App 内联系「TiuTiu服务」。")
                .setPositiveButton("我知道了", null)
                .show();
    }


    private void afterLogin(JSONObject data) {
        Api.token = data.optString("token");
        JSONObject u = data.optJSONObject("user");
        Api.me = (u == null) ? new JSONObject() : u;
        Api.save(this);
        boolean needProfile = Api.me.optInt("profile_done", 1) == 0;
        boolean firstRun = !getSharedPreferences("onboard", MODE_PRIVATE)
                .getBoolean("seen", false);
        Class<?> next = AdminBuild.ADMIN ? AdminPanelActivity.class
                : (firstRun ? OnboardingActivity.class
                   : (needProfile ? SetupProfileActivity.class : MainActivity.class));
        startActivity(new Intent(this, next));
        finish();
    }

    private void showEmailLogin() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);

        final EditText email = new EditText(this);
        email.setHint("邮箱地址");
        email.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        box.addView(email);

        LinearLayout codeRow = new LinearLayout(this);
        codeRow.setOrientation(LinearLayout.HORIZONTAL);
        final EditText code = new EditText(this);
        code.setHint("6 位验证码");
        code.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        codeRow.addView(code, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView send = new TextView(this);
        send.setText("获取验证码");
        send.setTextSize(12.5f);
        send.setTextColor(0xFF0A84FF);
        send.setPadding(dp(12), dp(10), 0, dp(10));
        codeRow.addView(send);
        box.addView(codeRow);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("邮箱验证码登录")
                .setView(box)
                .setPositiveButton("登录", null)
                .setNegativeButton("取消", null)
                .create();
        dialog.show();

        send.setOnClickListener(v -> {
            String mail = email.getText().toString().trim();
            if (mail.isEmpty()) { showError("请输入邮箱"); return; }
            send.setEnabled(false);
            Api.emailRequest(mail, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    showError("验证码已发送，请查收邮箱");
                    send.setText("已发送");
                    send.postDelayed(() -> {
                        send.setEnabled(true);
                        send.setText("重新获取");
                    }, 60000);
                }
                @Override public void err(String c, String m) {
                    send.setEnabled(true);
                    showError(m);
                }
            });
        });

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String mail = email.getText().toString().trim();
            String cd = code.getText().toString().trim();
            if (mail.isEmpty() || cd.isEmpty()) { showError("请填写邮箱和验证码"); return; }
            Api.emailLogin(mail, cd, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    dialog.dismiss();
                    afterLogin(d);
                }
                @Override public void err(String c, String m) { showError(m); }
            });
        });
    }


    private EditText mailField(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        return e;
    }

    private EditText plainField(String hint, boolean password) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(password
                ? android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                : android.text.InputType.TYPE_CLASS_TEXT);
        return e;
    }

    private LinearLayout codeRow(LinearLayout parent, EditText code) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(code, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView send = new TextView(this);
        send.setText("获取验证码");
        send.setTextSize(12.5f);
        send.setTextColor(0xFF0A84FF);
        send.setPadding(dp(12), dp(10), 0, dp(10));
        row.addView(send);
        parent.addView(row);
        send.setOnClickListener(v -> {
            EditText mail = (EditText) parent.getTag();
            String addr = mail == null ? "" : mail.getText().toString().trim();
            if (addr.isEmpty()) { showError("请先填邮箱"); return; }
            send.setEnabled(false);
            Api.emailRequest(addr, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    showError("验证码已发送，请查收邮箱");
                    send.setText("已发送");
                    send.postDelayed(() -> { send.setEnabled(true); send.setText("重新获取"); }, 60000);
                }
                @Override public void err(String c, String m) { send.setEnabled(true); showError(m); }
            });
        });
        return row;
    }

    private void showNumberDialog(String no, String title, String sub) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(sub + "\n\n你的 TiuTiu号是\n\n#" + no
                        + "\n\n请记好，登录要用它。")
                .setPositiveButton("去登录", (d, w) -> {})
                .show();
    }

    private void showRegister() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);

        final EditText mail = mailField("邮箱地址（用于找回密码）");
        box.addView(mail);
        box.setTag(mail);

        final EditText code = new EditText(this);
        code.setHint("6 位验证码");
        code.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        codeRow(box, code);

        final EditText name = plainField("名字（2-32 字，可重复）", false);
        box.addView(name);
        final EditText pwd = plainField("密码（至少 6 位）", true);
        box.addView(pwd);

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("注册账号")
                .setMessage("需要邮箱验证码")
                .setView(box)
                .setPositiveButton("注册", null)
                .setNegativeButton("取消", null)
                .create();
        dlg.show();

        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String m = mail.getText().toString().trim();
            String c = code.getText().toString().trim();
            String n = name.getText().toString().trim();
            String p = pwd.getText().toString().trim();
            if (m.isEmpty() || c.isEmpty() || n.isEmpty() || p.isEmpty()) {
                showError("四项都要填");
                return;
            }
            Api.emailRegister(m, c, n, p, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    dlg.dismiss();
                    JSONObject u = d.optJSONObject("user");
                    Api.token = d.optString("token");
                    Api.me = (u == null) ? new JSONObject() : u;
                    Api.save(LoginActivity.this);
                    showNumberDialog(Api.me.optString("no"),
                            "注册成功", "名字：" + Api.me.optString("nickname"));
                }
                @Override public void err(String cc, String mm) { showError(mm); }
            });
        });
    }

    private void showReset() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);

        final EditText mail = mailField("注册时用的邮箱");
        box.addView(mail);
        box.setTag(mail);

        final EditText code = new EditText(this);
        code.setHint("6 位验证码");
        code.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        codeRow(box, code);

        final EditText pwd = plainField("新密码（至少 6 位）", true);
        box.addView(pwd);

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("忘记密码")
                .setMessage("用注册邮箱接收验证码，重设密码")
                .setView(box)
                .setPositiveButton("重设密码", null)
                .setNegativeButton("取消", null)
                .create();
        dlg.show();

        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String m = mail.getText().toString().trim();
            String c = code.getText().toString().trim();
            String p = pwd.getText().toString().trim();
            if (m.isEmpty() || c.isEmpty() || p.isEmpty()) { showError("三项都要填"); return; }
            Api.emailReset(m, c, p, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    dlg.dismiss();
                    showNumberDialog(d.optString("no"), "密码已重设",
                            "请用 TiuTiu号 + 新密码登录");
                }
                @Override public void err(String cc, String mm) { showError(mm); }
            });
        });
    }

    private void showInfo(String title, String body) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(body)
                .setPositiveButton("知道了", null)
                .show();
    }

    // ---------------------------------------------------------------- 控件

    private EditText inputRow(LinearLayout parent, String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(0xFF6E757F);
        et.setTextSize(15);
        et.setTextColor(0xFFE8EAED);
        et.setSingleLine(true);
        et.setInputType(inputType);
        et.setBackgroundColor(Color.TRANSPARENT);
        et.setPadding(dp(16), dp(15), dp(16), dp(15));
        parent.addView(et, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return et;
    }

    private TextView link(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setTextColor(0xFF0A7BF5);
        t.setPadding(dp(6), dp(4), dp(6), dp(4));
        return t;
    }

    /** 运行时绘制 Logo：圆角渐变底 + 白色 T + 圆点 */
    private Bitmap logoBitmap(int size) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        RectF rect = new RectF(0, 0, size, size);
        p.setColor(0xFF0B0B0C);
        c.drawRoundRect(rect, size * 0.235f, size * 0.235f, p);

        p.setColor(Color.WHITE);
        float s = size / 108f;
        c.drawRoundRect(new RectF(28 * s, 30 * s, 80 * s, 45 * s), 7 * s, 7 * s, p);
        c.drawRoundRect(new RectF(47 * s, 45 * s, 61 * s, 82 * s), 7 * s, 7 * s, p);
        return bmp;
    }

    private GradientDrawable rounded(int fill, int radius, int strokeColor, int strokeWidth) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radius);
        if (strokeWidth > 0) d.setStroke(strokeWidth, strokeColor);
        return d;
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
