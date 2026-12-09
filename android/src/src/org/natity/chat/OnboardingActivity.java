package org.natity.chat;

import android.app.Activity;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 首次启动的引导页（内置插画） */
public class OnboardingActivity extends Activity {

    private static final int SLIDES = 8;
    private int index = 0;
    private ImageView shot;
    private LinearLayout dots;
    private TextView next;

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0E1013);

        shot = new ImageView(this);
        shot.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(shot, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setBackgroundColor(0xFF0E1013);
        bottom.setPadding(dp(24), dp(18), dp(24), dp(28));

        dots = new LinearLayout(this);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER);
        bottom.addView(dots);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.setMargins(0, dp(20), 0, 0);
        bottom.addView(actions, alp);

        TextView skip = new TextView(this);
        skip.setText("跳过");
        skip.setTextSize(14);
        skip.setTextColor(0xFF8A9099);
        skip.setGravity(Gravity.CENTER);
        skip.setPadding(dp(20), dp(14), dp(20), dp(14));
        skip.setOnClickListener(v -> enter());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        actions.addView(skip, slp);

        next = new TextView(this);
        next.setText("下一步");
        next.setTextSize(14.5f);
        next.setTextColor(Color.WHITE);
        next.setGravity(Gravity.CENTER);
        next.setBackground(Ui.round(0xFF0A84FF, dp(20)));
        next.setPadding(dp(26), dp(12), dp(26), dp(12));
        next.setOnClickListener(v -> {
            if (index >= SLIDES - 1) enter();
            else show(index + 1);
        });
        actions.addView(next);

        root.addView(bottom);
        setContentView(root);
        show(0);
    }

    private void show(int i) {
        index = i;
        try {
            shot.setImageBitmap(BitmapFactory.decodeStream(
                    getAssets().open("onboarding/slide" + String.format("%02d", i + 1) + ".png")));
        } catch (Exception ignored) {}
        next.setText(i >= SLIDES - 1 ? "开始使用" : "下一步");

        dots.removeAllViews();
        for (int k = 0; k < SLIDES; k++) {
            View dot = new View(this);
            int size = dp(k == i ? 8 : 6);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(dp(3), 0, dp(3), 0);
            dot.setLayoutParams(lp);
            dot.setBackground(Ui.round(k == i ? 0xFF0A84FF : 0xFF3A4048, size / 2));
            dots.addView(dot);
        }
    }

    private void enter() {
        getSharedPreferences("onboard", MODE_PRIVATE).edit()
                .putBoolean("seen", true).apply();
        boolean needProfile = Api.me.optInt("profile_done", 1) == 0;
        Class<?> target = AdminBuild.ADMIN ? AdminPanelActivity.class
                : (needProfile ? SetupProfileActivity.class : MainActivity.class);
        startActivity(new Intent(this, target));
        finish();
    }

    private int dp(int v) { return Math.round(getResources().getDisplayMetrics().density * v); }
}
