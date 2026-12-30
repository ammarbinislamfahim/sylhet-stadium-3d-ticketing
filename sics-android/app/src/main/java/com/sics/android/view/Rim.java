package com.sics.android.view;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** The lit edge of a pane of glass. */
final class Rim extends Drawable {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int top;
    private final int low;
    private final float radius;

    Rim(int top, int low, float radius, float thickness) {
        this.top = top;
        this.low = low;
        this.radius = radius;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(thickness);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        paint.setShader(new LinearGradient(0, b.top, 0, Math.max(b.top + 1, b.bottom), top, low, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        float in = paint.getStrokeWidth() / 2f;
        float r = Math.min(radius, Math.min(b.width(), b.height()) / 2f) - in;
        canvas.drawRoundRect(b.left + in, b.top + in, b.right - in, b.bottom - in, r, r, paint);
    }

    @Override
    public void setAlpha(int alpha) { paint.setAlpha(alpha); }

    @Override
    public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }

    @Override
    public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
