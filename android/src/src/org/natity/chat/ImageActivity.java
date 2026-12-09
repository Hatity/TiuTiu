package org.natity.chat;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 全屏看图 */
public class ImageActivity extends Activity {

    public static void open(Context c, String url) {
        Intent i = new Intent(c, ImageActivity.class);
        i.putExtra("url", url);
        c.startActivity(i);
    }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        String url = getIntent().getStringExtra("url");
        LinearLayout root = UiKit.v(this);
        root.setBackgroundColor(0xFF000000);
        root.setGravity(Gravity.CENTER);
        root.setClickable(true);
        root.setOnClickListener(v -> finish());

        ImageView iv = new ImageView(this);
        iv.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(iv);

        TextView hint = UiKit.text(this, "点击任意处返回", 12, 0xFFBBBBBB, false);
        hint.setGravity(Gravity.CENTER);
        UiKit.pad(hint, this, 0, 12, 0, 20);
        root.addView(hint);

        setContentView(root);
        ImageLoader.load(url, iv, 1600);
    }
}
