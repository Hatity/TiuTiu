package org.natity.chat;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 帮助中心：加载内置 HTML（离线可用） */
public class HelpActivity extends Activity {

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0E1013);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0xFF12151A);
        bar.setPadding(dp(12), 0, dp(12), 0);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        android.widget.ImageView back = UiKit.icon(this, R.drawable.ic_back, 22, 0xFFE8EAED);
        back.setOnClickListener(v -> finish());
        bar.addView(back);

        TextView title = UiKit.text(this, "帮助中心", 16, 0xFFE8EAED, true);
        UiKit.pad(title, this, 12, 0, 0, 0);
        bar.addView(title);
        root.addView(bar);

        WebView web = new WebView(this);
        web.setBackgroundColor(0xFF0E1013);
        web.getSettings().setJavaScriptEnabled(false);
        web.loadUrl("file:///android_asset/help/index.html");
        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private int dp(int v) { return Math.round(getResources().getDisplayMetrics().density * v); }
}
