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
        RectF full = new RectF(getBounds());

        // 气泡主体：给尾巴留出位置，全部画在 bounds 内，避免被裁切
        if (mine) {
            body.set(full.left, full.top, full.right - tail, full.bottom);
        } else {
            body.set(full.left + tail, full.top, full.right, full.bottom);
        }

        path.reset();
        path.addRoundRect(body, radius, radius, Path.Direction.CW);

        Path t = new Path();
        float top = body.top + radius * 0.9f;
        if (mine) {
            t.moveTo(body.right - 2, top);
            t.quadTo(body.right + tail * 0.85f, top + tail * 0.45f,
                     full.right, top + tail * 0.95f);
            t.quadTo(body.right + tail * 0.6f, top + tail * 1.35f,
                     body.right - 2, top + tail * 1.9f);
        } else {
            t.moveTo(body.left + 2, top);
            t.quadTo(body.left - tail * 0.85f, top + tail * 0.45f,
                     full.left, top + tail * 0.95f);
            t.quadTo(body.left - tail * 0.6f, top + tail * 1.35f,
                     body.left + 2, top + tail * 1.9f);
        }
        t.close();
        path.addPath(t);

        canvas.drawPath(path, paint);
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }

    @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    /** 尾巴占用的额外宽度（dp） */
    public static int tailWidth() { return 7; }

    static Bubble mine(float density) { return new Bubble(0xFF0A84FF, true, 13, density); }

    static Bubble other(float density) { return new Bubble(0xFF232830, false, 13, density); }
}
