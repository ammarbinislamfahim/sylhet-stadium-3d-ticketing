package com.sics.android.view;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.sics.core.stadium.ViewScale;

/** How good the view is: a ring filled as far as the score goes, in the colour of the score. */
@SuppressLint("ViewConstructor")
final class ScoreRing extends View {

    private static float last;
    private final Skin skin;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean onPhoto;
    private final int size;
    private float shown;

    ScoreRing(Skin skin, double sizeDp, int score, boolean onPhoto) {
        super(skin.context);
        this.skin = skin;
        this.onPhoto = onPhoto;
        this.size = skin.dp(sizeDp);
        shown = score;
        setContentDescription("View " + score + " out of 100");
        if (onPhoto) return;
        ValueAnimator a = ValueAnimator.ofFloat(last, score).setDuration(650);
        a.setInterpolator(new DecelerateInterpolator(2f));
        a.addUpdateListener(v -> {
            shown = (float) v.getAnimatedValue();
            invalidate();
        });
        last = score;
        a.start();
    }

    @Override
    protected void onMeasure(int w, int h) { setMeasuredDimension(size, size); }

    @Override
    protected void onDraw(Canvas canvas) {
        float thick = size * 0.1f;
        float c = size / 2f;
        float in = thick / 2f + (onPhoto ? skin.dp(2) : 0);
        if (onPhoto) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xC20C0A1C);
            canvas.drawCircle(c, c, c, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(thick);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(onPhoto ? 0x30FFFFFF : skin.rail);
        canvas.drawCircle(c, c, c - in, paint);
        paint.setColor(0xFF000000 | ViewScale.colour(Math.round(shown)));
        canvas.drawArc(in, in, size - in, size - in, -90, 3.6f * shown, false, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(onPhoto ? 0xFFFFFFFF : skin.ink);
        paint.setTypeface(skin.board);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(size * 0.42f);
        canvas.drawText(String.valueOf(Math.round(shown)), c, c + size * 0.15f, paint);
    }
}
