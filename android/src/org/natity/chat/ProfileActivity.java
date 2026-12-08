package org.natity.chat;

import android.app.Activity;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.view.ViewGroup;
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

        avatarView = new android.widget.ImageView(this);
        int avSize = Ui.dp(this, 80);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(avSize, avSize);
        alp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        avatarView.setLayoutParams(alp);
        Avatar.bind(this, avatarView, Api.myId(), Api.myNick(), Api.me.optString("avatar"), 80);
        avatarView.setOnClickListener(v -> pickAvatar());
        body.addView(avatarView);

        TextView hint = UiKit.small(this, "点击更换头像");
        hint.setGravity(android.view.Gravity.CENTER);
        UiKit.pad(hint, this, 0, 8, 0, 16);
        body.addView(hint);

        body.addView(UiKit.text(this, "性别", 14, UiKit.TEXT, true));
        body.addView(UiKit.space(this, 6));
        LinearLayout genders = UiKit.h(this);
        genderRow(genders);
        body.addView(genders);
        body.addView(UiKit.space(this, 14));
        body.addView(UiKit.text(this, "昵称", 14, UiKit.TEXT, true));
        body.addView(UiKit.space(this, 6));
        nick = UiKit.edit(this, "输入昵称");
        nick.setText(Api.me.optString("nickname"));
        body.addView(nick);

        body.addView(UiKit.space(this, 20));
        TextView save = UiKit.primary(this, "保存");
        save.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));
        body.addView(save);

        body.addView(UiKit.space(this, 18));

        TextView fav = UiKit.button(this, "我的收藏", 0xFFEDEFF3, UiKit.TEXT);
        fav.setOnClickListener(v -> showFavorites());
        body.addView(fav, new android.widget.LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));

        body.addView(UiKit.space(this, 24));
        body.addView(UiKit.text(this, "关于", 14, UiKit.TEXT, true));
        body.addView(UiKit.space(this, 6));
        body.addView(UiKit.small(this, "TiuTiu 1.0.0 · 轻量级即时通讯客户端"));
        body.addView(UiKit.small(this, "服务端：natity.org · 纯文字/图片/表情/文件"));

        root.addView(body);
        setContentView(root);

        save.setOnClickListener(v -> {
            if (uploading) {
                Ui.toast(this, "头像还在上传，请稍候再保存");
                return;
            }
            JSONObject patch = new JSONObject();
            try {
                patch.put("nickname", nick.getText().toString().trim());
                if (!pendingGender.isEmpty()) patch.put("gender", pendingGender);
            } catch (Exception ignored) {}
            Api.updateMe(patch, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    Api.me = d;
                    Api.save(ProfileActivity.this);
                    ImageLoader.clearCache(ProfileActivity.this);
                    Ui.toast(ProfileActivity.this, "已保存");
                    finish();
                }
                @Override public void err(String c, String m) { Ui.toast(ProfileActivity.this, m); }
            });
        });
    }

    private void showFavorites() {
        Api.favorites(new Api.ArrCb() {
            @Override public void ok(org.json.JSONArray a) {
                if (a.length() == 0) {
                    new android.app.AlertDialog.Builder(ProfileActivity.this)
                            .setTitle("我的收藏").setMessage("还没有收藏的消息")
                            .setPositiveButton("知道了", null).show();
                    return;
                }
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < a.length(); i++) {
                    org.json.JSONObject o = a.optJSONObject(i);
                    if (o == null) continue;
                    String tp = o.optString("type");
                    String content = o.optString("content");
                    String label = "text".equals(tp) ? content
                            : "image".equals(tp) ? "[图片]"
                            : "sticker".equals(tp) ? "[表情]"
                            : "file".equals(tp) ? "[文件] " + content : "[消息]";
                    sb.append("· ").append(label).append("\n");
                }
                new android.app.AlertDialog.Builder(ProfileActivity.this)
                        .setTitle("我的收藏（" + a.length() + "）")
                        .setMessage(sb.toString())
                        .setPositiveButton("知道了", null)
                        .show();
            }
            @Override public void err(String code, String msg) { Ui.toast(ProfileActivity.this, msg); }
        });
    }


    private static final int REQ_AVATAR = 5001;
    private android.widget.ImageView avatarView;
    private String pendingAvatar = "";
    private String pendingGender = "";
    private boolean uploading = false;

    private void pickAvatar() {
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        startActivityForResult(android.content.Intent.createChooser(i, "选择头像"), REQ_AVATAR);
    }

    @Override protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_AVATAR || res != RESULT_OK || data == null || data.getData() == null) return;
        try (java.io.InputStream is = getContentResolver().openInputStream(data.getData())) {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            final byte[] bytes = bos.toByteArray();
            if (bytes.length > 8 * 1024 * 1024) { Ui.toast(this, "图片太大，请选 8 MB 以内"); return; }
            android.graphics.Bitmap bmp =
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bmp != null) avatarView.setImageBitmap(Avatar.circle(bmp));

            uploading = true;
            Ui.toast(this, "正在上传头像…");
            Api.upload("avatar.png", "image/png", bytes, new Api.Cb() {
                @Override public void ok(JSONObject d) {
                    final String path = "/api/files/" + d.optString("id");
                    pendingAvatar = path;
                    JSONObject patch = new JSONObject();
                    try { patch.put("avatar", path); } catch (Exception ignored) {}
                    Api.updateMe(patch, new Api.Cb() {
                        @Override public void ok(JSONObject me) {
                            uploading = false;
                            Api.me = me;
                            Api.save(ProfileActivity.this);
                            ImageLoader.clearCache(ProfileActivity.this);
                            Avatar.bind(ProfileActivity.this, avatarView, Api.myId(),
                                    Api.myNick(), path, 80);
                            Ui.toast(ProfileActivity.this, "头像已更新");
                        }
                        @Override public void err(String c, String m) {
                            uploading = false;
                            Ui.toast(ProfileActivity.this, "头像保存失败：" + m);
                        }
                    });
                }
                @Override public void err(String c, String m) {
                    uploading = false;
                    Ui.toast(ProfileActivity.this, "上传失败：" + m);
                }
            });
        } catch (Exception e) {
            Ui.toast(this, "读取图片失败");
        }
    }

    private void genderRow(LinearLayout parent) {
        String[] labels = {"不愿透露", "男", "女"};
        String[] values = {"secret", "male", "female"};
        String cur = Api.me.optString("gender", "");
        if (cur.isEmpty()) cur = "secret";
        for (int i = 0; i < labels.length; i++) {
            final String v = values[i];
            TextView t = UiKit.text(this, labels[i], 13.5f,
                    v.equals(cur) ? 0xFFFFFFFF : UiKit.TEXT, false);
            t.setGravity(android.view.Gravity.CENTER);
            t.setBackground(Ui.round(v.equals(cur) ? UiKit.ACCENT : 0xFF1F232A, Ui.dp(this, 10)));
            UiKit.pad(t, this, 0, 10, 0, 10);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(0, 0, Ui.dp(this, 8), 0);
            parent.addView(t, lp);
            t.setOnClickListener(x -> {
                pendingGender = v;
                for (int k = 0; k < parent.getChildCount(); k++) {
                    TextView tv = (TextView) parent.getChildAt(k);
                    boolean on = values[k].equals(v);
                    tv.setTextColor(on ? 0xFFFFFFFF : UiKit.TEXT);
                    tv.setBackground(Ui.round(on ? UiKit.ACCENT : 0xFF1F232A, Ui.dp(this, 10)));
                }
            });
        }
    }

}
