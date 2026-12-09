package org.natity.chat;

import android.app.Activity;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** 首次进入前必须设置头像 */
public class SetupAvatarActivity extends Activity {

    private static final int REQ_PICK = 2001;

    private ImageView preview;
    private TextView hint;
    private TextView action;

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        Api.load(this);
        if (Api.token.isEmpty()) { finish(); return; }

        LinearLayout root = UiKit.v(this);
        root.setBackgroundColor(UiKit.BG);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        UiKit.pad(root, this, 24, 56, 24, 24);

        root.addView(UiKit.text(this, "设置头像", 24, UiKit.TEXT, true));
        TextView sub = UiKit.sub(this, "头像会显示在聊天、好友列表和群聊里\n设置后才能进入");
        sub.setGravity(Gravity.CENTER);
        UiKit.pad(sub, this, 0, 10, 0, 34);
        root.addView(sub);

        preview = new ImageView(this);
        int size = Ui.dp(this, 128);
        preview.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        preview.setImageBitmap(Ui.avatar(Api.myNick(), size, Api.myId()));
        root.addView(preview);

        root.addView(UiKit.space(this, 26));

        action = UiKit.primary(this, "从相册选择图片");
        action.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));
        root.addView(action);

        hint = UiKit.small(this, "支持 JPG / PNG，建议正方形，会自动裁剪为圆形");
        hint.setGravity(Gravity.CENTER);
        UiKit.pad(hint, this, 0, 14, 0, 0);
        root.addView(hint);

        TextView later = UiKit.ghost(this, "退出登录");
        later.setGravity(Gravity.CENTER);
        later.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        UiKit.pad(later, this, 0, 30, 0, 0);
        root.addView(later);

        setContentView(root);

        action.setOnClickListener(v -> pick());
        later.setOnClickListener(v -> {
            Api.logoutRemote();
            Api.logout(this);
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }

    private void pick() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(i, "选择头像"), REQ_PICK);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        byte[] bytes = readBytes(uri);
        if (bytes == null || bytes.length == 0) { Ui.toast(this, "读取图片失败"); return; }
        if (bytes.length > 8 * 1024 * 1024) { Ui.toast(this, "图片过大，请选择 8 MB 以内的图片"); return; }

        action.setEnabled(false);
        action.setText("上传中…");
        String name = queryName(uri);

        Api.upload(name, Ui.mimeOf(name), bytes, new Api.Cb() {
            @Override public void ok(JSONObject d) {
                String fileId = d.optString("id");
                JSONObject patch = new JSONObject();
                try { patch.put("avatar", "/api/files/" + fileId); } catch (Exception ignored) {}
                Api.updateMe(patch, new Api.Cb() {
                    @Override public void ok(JSONObject me) {
                        Api.me = me;
                        Api.save(SetupAvatarActivity.this);
                        Ui.toast(SetupAvatarActivity.this, "头像已设置");
                        startActivity(new Intent(SetupAvatarActivity.this, MainActivity.class));
                        finish();
                    }
                    @Override public void err(String c, String m) {
                        action.setEnabled(true);
                        action.setText("从相册选择图片");
                        Ui.toast(SetupAvatarActivity.this, m);
                    }
                });
            }
            @Override public void err(String c, String m) {
                action.setEnabled(true);
                action.setText("从相册选择图片");
                Ui.toast(SetupAvatarActivity.this, m);
            }
        });

        // 本地先预览
        try {
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bmp != null) preview.setImageBitmap(Avatar.circle(bmp));
        } catch (Exception ignored) {}
    }

    private String queryName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String s = c.getString(idx);
                    if (s != null && !s.isEmpty()) return s;
                }
            }
        } catch (Exception ignored) {}
        return "avatar.png";
    }

    private byte[] readBytes(Uri uri) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) return null;
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    @Override public void onBackPressed() {
        // 未设置头像不允许返回
        Ui.toast(this, "请先设置头像");
    }
}
