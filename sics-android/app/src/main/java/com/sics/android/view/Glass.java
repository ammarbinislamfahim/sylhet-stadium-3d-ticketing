package com.sics.android.view;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.View;

/** Frosted glass over the sharp part of the ground: the blurred copy of exactly what is behind it, then a tint. */
final class Glass extends Drawable {

    private final GroundView ground;
    private final View view;
    private final float radius;
    private final Drawable face;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final int[] here = new int[2];
    private final int[] there = new int[2];

    private Glass(GroundView ground, View view, Skin skin, double radiusDp) {
        this.ground = ground;
        this.view = view;
        this.radius = skin.dp(radiusDp);
        this.face = Skin.rimmed(skin.tint, skin.rimTop, skin.rimLow, radius, Math.max(1, skin.dp(1)));
    }

    static <V extends View> V under(V view, GroundView ground, Skin skin, double radiusDp) {
        view.setBackground(new Glass(ground, view, skin, radiusDp));
        ground.addGlass(view);
        if (view.isClickable()) view.setForeground(skin.touch(radiusDp, skin.ink));
        return view;
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect bounds) { face.setBounds(bounds); }

    @Override
    public void draw(Canvas canvas) {
        view.getLocationInWindow(here);
        ground.getLocationInWindow(there);
        android.graphics.Rect b = getBounds();
        float r = Math.min(radius, Math.min(b.width(), b.height()) / 2f);
        ground.eachSoft(there[0] - here[0], there[1] - here[1], (shader, opacity) -> {
            paint.setShader(shader);
            paint.setAlpha(Math.round(255 * opacity));
            canvas.drawRoundRect(b.left, b.top, b.right, b.bottom, r, r, paint);
        });
        face.draw(canvas);
    }

    @Override
    public void setAlpha(int alpha) { }

    @Override
    public void setColorFilter(ColorFilter filter) { }

    @Override
    public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
