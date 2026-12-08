package org.natity.chat;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** 首次进入：昵称 + 性别（头像可选） */
public class SetupProfileActivity extends Activity {

    private static final int REQ_PICK = 3001;

    private ImageView avatarView;
    private EditText etNick;
    private TextView genderSecret, genderMale, genderFemale;
    private String gender = "secret";
    private String avatarPath = "";

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        Api.load(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFFF2F3F5);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(22), dp(44), dp(22), dp(30));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("完善资料");
        title.setTextSize(22);
        title.setTypeface(null, 1);
        title.setTextColor(0xFF101114);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("头像可以不设置，昵称和性别可以随时改");
        sub.setTextSize(12.5f);
        sub.setTextColor(0xFF7C838D);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, dp(20));
        root.addView(sub);

        avatarView = new ImageView(this);
        int size = dp(96);
        avatarView.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        avatarView.setImageBitmap(placeholder(size));
        avatarView.setOnClickListener(v -> pickImage());
        root.addView(avatarView);

        TextView pick = new TextView(this);
        pick.setText("点击设置头像（可跳过）");
        pick.setTextSize(12);
        pick.setTextColor(0xFF0A84FF);
        pick.setPadding(0, dp(8), 0, dp(18));
        pick.setOnClickListener(v -> pickImage());
        root.addView(pick);

        TextView nickLabel = new TextView(this);
        nickLabel.setText("昵称");
        nickLabel.setTextSize(13);
        nickLabel.setTextColor(0xFF101114);
        nickLabel.setPadding(0, 0, 0, dp(6));
        root.addView(nickLabel);

        etNick = new EditText(this);
        etNick.setHint("给自己起个名字");
        etNick.setTextSize(15);
        etNick.setText(Api.myNick());
        etNick.setSingleLine(true);
        etNick.setFilters(new android.text.InputFilter[]{
                new android.text.InputFilter.LengthFilter(15)});
        etNick.setBackgroundColor(Color.WHITE);
        etNick.setPadding(dp(14), dp(12), dp(14), dp(12));
        root.addView(etNick, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView genderLabel = new TextView(this);
        genderLabel.setText("性别");
        genderLabel.setTextSize(13);
        genderLabel.setTextColor(0xFF101114);
        genderLabel.setPadding(0, dp(18), 0, dp(6));
        root.addView(genderLabel);

        LinearLayout genders = new LinearLayout(this);
        genders.setOrientation(LinearLayout.HORIZONTAL);
        genderSecret = genderChip(genders, "不愿透露", "secret");
        genderMale = genderChip(genders, "男", "male");
        genderFemale = genderChip(genders, "女", "female");
        root.addView(genders);

        Button done = new Button(this);
        done.setText("进入 TiuTiu");
        done.setTextSize(15);
        done.setAllCaps(false);
        done.setTextColor(Color.WHITE);
        done.setBackgroundColor(0xFF0A84FF);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        dlp.setMargins(0, dp(30), 0, 0);
        root.addView(done, dlp);
        done.setOnClickListener(v -> save());

        TextView skip = new TextView(this);
        skip.setText("先不设置，直接进入");
        skip.setTextSize(12.5f);
        skip.setTextColor(0xFF7C838D);
        skip.setGravity(Gravity.CENTER);
        skip.setPadding(0, dp(14), 0, 0);
        skip.setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        });
        root.addView(skip);

        setContentView(scroll);
        updateGenderChips();
    }

    private TextView genderChip(LinearLayout parent, String text, String value) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13.5f);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(10), 0, dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(0, 0, dp(8), 0);
        parent.addView(t, lp);
        t.setOnClickListener(v -> {
            gender = value;
            updateGenderChips();
        });
        return t;
    }

    private void updateGenderChips() {
        TextView[] chips = {genderSecret, genderMale, genderFemale};
        String[] values = {"secret", "male", "female"};
        for (int i = 0; i < chips.length; i++) {
            boolean on = values[i].equals(gender);
            chips[i].setTextColor(on ? Color.WHITE : 0xFF101114);
            chips[i].setBackgroundColor(on ? 0xFF0A84FF : 0xFFFFFFFF);
        }
    }

    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        startActivityForResult(Intent.createChooser(i, "选择头像"), REQ_PICK);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            final byte[] bytes = bos.toByteArray();
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bmp != null) avatarView.setImageBitmap(Avatar.circle(bmp));

            Api.upload("avatar.png", "image/png", bytes, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    avatarPath = "/api/files/" + d.optString("id");
                    Ui.toast(SetupProfileActivity.this, "头像已上传");
                }
                @Override public void err(String c, String m) { Ui.toast(SetupProfileActivity.this, m); }
            });
        } catch (Exception e) {
            Ui.toast(this, "读取图片失败");
        }
    }

    private void save() {
        String nick = etNick.getText().toString().trim();
        if (nick.isEmpty()) { Ui.toast(this, "请填写昵称"); return; }

        JSONObject body = new JSONObject();
        try {
            body.put("nickname", nick);
            body.put("gender", gender);
            body.put("profile_done", 1);
            if (!avatarPath.isEmpty()) body.put("avatar", avatarPath);
        } catch (Exception ignored) {}

        Api.updateMe(body, new Api.Cb() {
            @Override public void ok(JSONObject d) {
                Api.me = d;
                Api.save(SetupProfileActivity.this);
                startActivity(new Intent(SetupProfileActivity.this, MainActivity.class));
                finish();
            }
            @Override public void err(String c, String m) { Ui.toast(SetupProfileActivity.this, m); }
        });
    }

    private Bitmap placeholder(int size) {
        return Ui.avatar(Api.myNick(), size, Api.myId());
    }

    private int dp(int v) { return Math.round(getResources().getDisplayMetrics().density * v); }

    @Override public void onBackPressed() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
