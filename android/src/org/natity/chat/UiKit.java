package org.natity.chat;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 纯代码构建界面，避免 XML 与 Java 不一致 */
public class UiKit {

    // 深色主题（对齐 QQ 暗色）
    public static final int BG = 0xFF0E1013;          // 页面底
    public static final int CARD = 0xFF171A1F;        // 卡片
    public static final int CARD2 = 0xFF1F232A;       // 二级卡片 / 输入框
    public static final int TEXT = 0xFFE8EAED;        // 主文字
    public static final int SUB = 0xFF8A9099;         // 次要文字
    public static final int ACCENT = 0xFF0A84FF;      // QQ 蓝
    public static final int LINE = 0xFF23272E;        // 分隔线
    public static final int PRESS = 0xFF23272E;       // 按压态

    public static LinearLayout v(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout h(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static TextView title(Context c, String s) {
        return text(c, s, 17, TEXT, true);
    }

    public static TextView sub(Context c, String s) {
        return text(c, s, 13, SUB, false);
    }

    public static EditText edit(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextSize(15);
        e.setBackground(Ui.roundStroke(0xFFFFFFFF, LINE, Ui.dp(c, 10), Ui.dp(c, 1)));
        int p = Ui.dp(c, 12);
        e.setPadding(p, p, p, p);
        e.setSingleLine(true);
        return e;
    }

    public static TextView button(Context c, String label, int bg, int fg) {
        TextView b = new TextView(c);
        b.setText(label);
        b.setTextSize(15);
        b.setTextColor(fg);
        b.setGravity(Gravity.CENTER);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(Ui.round(bg, Ui.dp(c, 10)));
        int pv = Ui.dp(c, 12);
        b.setPadding(Ui.dp(c, 16), pv, Ui.dp(c, 16), pv);
        b.setClickable(true);
        return b;
    }

    public static TextView primary(Context c, String label) {
        return button(c, label, ACCENT, Color.WHITE);
    }

    public static TextView ghost(Context c, String label) {
        return button(c, label, 0x00000000, SUB);
    }

    public static ImageView avatar(Context c, String name, int id, int sizeDp) {
        ImageView iv = new ImageView(c);
        int s = Ui.dp(c, sizeDp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
        iv.setLayoutParams(lp);
        iv.setImageBitmap(Ui.avatar(name, Math.max(96, s), id));
        return iv;
    }

    public static LinearLayout topBar(Context c, String title, View left, View right) {
        LinearLayout bar = h(c);
        bar.setBackgroundColor(CARD);
        int ph = Ui.dp(c, 12), pv = Ui.dp(c, 10);
        bar.setPadding(ph, pv, ph, pv);
        if (left != null) bar.addView(left);
        TextView t = text(c, title, 18, TEXT, true);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        t.setLayoutParams(lp);
        bar.addView(t);
        if (right != null) bar.addView(right);
        else bar.addView(new View(c), new LinearLayout.LayoutParams(Ui.dp(c, 40), 1));
        return bar;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(c, 0.6f)));
        v.setLayoutParams(lp);
        return v;
    }

    public static View space(Context c, int dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, Ui.dp(c, dp)));
        return v;
    }

    public static void pad(View v, Context c, int l, int t, int r, int b) {
        v.setPadding(Ui.dp(c, l), Ui.dp(c, t), Ui.dp(c, r), Ui.dp(c, b));
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static int px(Context c, float dp) { return Ui.dp(c, dp); }

    public static void bg(View v, int color) { v.setBackgroundColor(color); }

    public static TextView small(Context c, String s) { return text(c, s, 12, SUB, false); }

    public static void weight(View v) {
        v.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }

    /** 液态玻璃：半透明白 + 细边 + 大圆角 */
    public static android.graphics.drawable.GradientDrawable glass(android.content.Context c, int radiusDp) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(0xE61F232A);
        d.setCornerRadius(Ui.dp(c, radiusDp));
        d.setStroke(Math.max(1, Ui.dp(c, 1)), 0x332F3540);
        return d;
    }

    /** 顶部渐变（蓝 → 紫），底部两角圆 */
    public static android.graphics.drawable.GradientDrawable headerGradient(android.content.Context c) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF1B2537, 0xFF232036});
        float r = Ui.dp(c, 26);
        d.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r});
        return d;
    }

    /** 白色圆角卡片 */
    public static android.graphics.drawable.GradientDrawable card(android.content.Context c, int radiusDp) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(0xFF171A1F);
        d.setCornerRadius(Ui.dp(c, radiusDp));
        return d;
    }


    /** 「官方」小标签 */
    public static TextView officialBadge(android.content.Context c) {
        TextView t = new TextView(c);
        t.setText("官方");
        t.setTextSize(9.5f);
        t.setTextColor(0xFF0A84FF);
        t.setTypeface(null, Typeface.BOLD);
        android.graphics.drawable.GradientDrawable d =
                new android.graphics.drawable.GradientDrawable();
        d.setColor(0x1F0A84FF);
        d.setCornerRadius(Ui.dp(c, 4));
        d.setStroke(Math.max(1, Ui.dp(c, 1)), 0x660A84FF);
        t.setBackground(d);
        t.setPadding(Ui.dp(c, 4), Ui.dp(c, 1), Ui.dp(c, 4), Ui.dp(c, 1));
        return t;
    }

    /** 矢量图标 */
    public static ImageView icon(android.content.Context c, int resId, int sizeDp, int tint) {
        ImageView iv = new ImageView(c);
        int px = Ui.dp(c, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        iv.setImageResource(resId);
        if (tint != 0) iv.setColorFilter(tint);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }

}
