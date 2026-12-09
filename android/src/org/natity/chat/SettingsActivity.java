package org.natity.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 设置 */
public class SettingsActivity extends Activity {

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);

        LinearLayout root = UiKit.v(this);
        root.setBackgroundColor(0xFF0E1013);

        LinearLayout bar = UiKit.h(this);
        bar.setBackgroundColor(0xFF12151A);
        UiKit.pad(bar, this, 12, 0, 12, 0);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52)));
        android.widget.ImageView back = UiKit.icon(this, R.drawable.ic_back, 22, 0xFFE8EAED);
        back.setOnClickListener(v -> finish());
        bar.addView(back);
        TextView title = UiKit.text(this, "设置", 16, 0xFFE8EAED, true);
        UiKit.pad(title, this, 12, 0, 0, 0);
        bar.addView(title);
        root.addView(bar);

        LinearLayout group = UiKit.v(this);
        group.setBackgroundColor(0xFF14171C);
        UiKit.pad(group, this, 0, 0, 0, 0);
        root.addView(group);

        // 提示音开关
        final TextView soundValue = UiKit.text(this,
                Sound.enabled(this) ? "已开启" : "已关闭", 13.5f, 0xFF8A9099, false);
        View soundRow = row(group, "消息提示音", soundValue);
        soundRow.setOnClickListener(v -> {
            boolean on = !Sound.enabled(this);
            Sound.setEnabled(this, on);
            soundValue.setText(on ? "已开启" : "已关闭");
            if (on) Sound.play(this, "notify");
        });

        // 字体大小
        final TextView sizeValue = UiKit.text(this,
                getSharedPreferences("settings", MODE_PRIVATE).getInt("font_scale", 100) + "%",
                13.5f, 0xFF8A9099, false);
        View sizeRow = row(group, "字体大小", sizeValue);
        sizeRow.setOnClickListener(v -> {
            String[] opts = {"小（90%）", "标准（100%）", "大（110%）", "特大（120%）"};
            int[] vals = {90, 100, 110, 120};
            new AlertDialog.Builder(this)
                    .setTitle("字体大小")
                    .setItems(opts, (d, i) -> {
                        getSharedPreferences("settings", MODE_PRIVATE).edit()
                                .putInt("font_scale", vals[i]).apply();
                        sizeValue.setText(vals[i] + "%");
                        Ui.toast(this, "已保存，重新进入聊天生效");
                    }).show();
        });

        // 清缓存
        View cacheRow = row(group, "清除图片缓存", UiKit.text(this, "", 13.5f, 0xFF8A9099, false));
        cacheRow.setOnClickListener(v -> {
            long freed = ImageLoader.clearCache(this);
            Ui.toast(this, "已清理 " + Ui.size(freed));
        });

        LinearLayout group2 = UiKit.v(this);
        group2.setBackgroundColor(0xFF14171C);
        LinearLayout.LayoutParams g2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        g2lp.setMargins(0, Ui.dp(this, 12), 0, 0);
        group2.setLayoutParams(g2lp);
        root.addView(group2);

        View updateRow = row(group2, "检查更新",
                UiKit.text(this, "当前 " + Updater.currentVersion(this), 13.5f, 0xFF8A9099, false));
        updateRow.setOnClickListener(v -> Updater.check(this, new Updater.Callback() {
            @Override public void found(String version) { Updater.prompt(SettingsActivity.this, version); }
            @Override public void none() { Ui.toast(SettingsActivity.this, "已经是最新版本"); }
        }));

        View helpRow = row(group2, "帮助中心", chevron());
        helpRow.setOnClickListener(v -> startActivity(new Intent(this, HelpActivity.class)));

        View aboutRow = row(group2, "关于 TiuTiu", UiKit.text(this, "3.1.0", 13.5f, 0xFF8A9099, false));
        aboutRow.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("关于 TiuTiu")
                .setMessage("版本 4.3.0\n\nTiuTiu 即时通讯\n"
                        + "官网：tt.natity.org\n"
                        + "服务端：Natity 自建\n\n"
                        + "客户端不含广告与统计 SDK。")
                .setPositiveButton("知道了", null).show());

        View line = new View(this);
        line.setBackgroundColor(0xFF1C2027);
        root.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1));

        TextView logout = UiKit.text(this, "退出登录", 15.5f, 0xFFD93025, false);
        logout.setGravity(Gravity.CENTER);
        logout.setBackgroundColor(0xFF14171C);
        logout.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 16));
        root.addView(logout, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        logout.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("退出登录")
                .setMessage("确定要退出当前账号吗？")
                .setPositiveButton("退出", (d, w) -> {
                    Api.logoutRemote();
                    Api.logout(this);
                    startActivity(new Intent(this, LoginActivity.class));
                    finish();
                })
                .setNegativeButton("取消", null).show());

        setContentView(root);
    }

    private View row(LinearLayout parent, String label, View right) {
        LinearLayout row = UiKit.h(this);
        UiKit.pad(row, this, 16, 15, 16, 15);
        TextView t = UiKit.text(this, label, 15.5f, 0xFFE8EAED, false);
        row.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(right);
        parent.addView(row);

        View line = new View(this);
        line.setBackgroundColor(0xFF1C2027);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.setMargins(Ui.dp(this, 16), 0, 0, 0);
        parent.addView(line, lp);
        return row;
    }

    private View chevron() {
        android.widget.ImageView v = UiKit.icon(this, R.drawable.ic_back, 15, 0xFF3C424B);
        v.setRotation(180f);
        return v;
    }
}
