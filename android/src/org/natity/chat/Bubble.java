package org.natity.chat;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** 带小尾巴的聊天气泡 */
public class Bubble extends Drawable {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF body = new RectF();
    private final boolean mine;
    private final float radius;
    private final float tail;

    public Bubble(int color, boolean mine, float radiusDp, float density) {
        paint.setColor(color);
        this.mine = mine;
        this.radius = radiusDp * density;
        this.tail = 7f * density;
    }

    @Override public void draw(Canvas canvas) {
        RectF b = new RectF(getBounds());
        body.set(b.left, b.top, b.right, b.bottom);

        path.reset();
        path.addRoundRect(body, radius, radius, Path.Direction.CW);

        // 小尾巴：自己画在右侧，对方画在左侧
        Path t = new Path();
        float top = b.top + radius * 1.35f;
        if (mine) {
            t.moveTo(b.right - 3, top);
            t.quadTo(b.right + tail * 0.9f, top + tail * 0.45f,
                     b.right + tail, top + tail * 0.75f);
            t.quadTo(b.right + tail * 0.55f, top + tail * 1.25f,
                     b.right - 3, top + tail * 1.7f);
        } else {
            t.moveTo(b.left + 3, top);
            t.quadTo(b.left - tail * 0.9f, top + tail * 0.45f,
                     b.left - tail, top + tail * 0.75f);
            t.quadTo(b.left - tail * 0.55f, top + tail * 1.25f,
                     b.left + 3, top + tail * 1.7f);
        }
        t.close();
        path.addPath(t);

        canvas.drawPath(path, paint);
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }

    @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    /** 尾巴占用的额外宽度（dp） */
    public static int tailWidth() { return 8; }

    static Bubble mine(float density) { return new Bubble(0xFF0A84FF, true, 13, density); }

    static Bubble other(float density) { return new Bubble(0xFF232830, false, 13, density); }
}
