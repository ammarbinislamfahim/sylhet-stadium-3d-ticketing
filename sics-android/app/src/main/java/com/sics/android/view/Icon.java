package com.sics.android.view;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** A round button with a line drawing on a 24 by 24 grid. */
@SuppressLint("ViewConstructor")
final class Icon extends View {

    enum Shape { SUN, LAMPS, BACK, LIVE }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Shape shape;
    private final float unit;
    private final boolean lit;

    Icon(Skin skin, Shape shape, int colour, boolean lit, String words, Runnable action) {
        super(skin.context);
        this.shape = shape;
        this.lit = lit;
        unit = skin.dp(22) / 24f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(colour);
        draw();
        setContentDescription(words);
        setOnClickListener(v -> action.run());
        setFocusable(true);
        Skin.asButton(this);
        Skin.press(this);
    }

    private void line(float... p) {
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
    }

    private void draw() {
        switch (shape) {
            case SUN:
                path.addCircle(12, 12, 5, Path.Direction.CW);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    line((float) (12 + 8.2 * Math.cos(a)), (float) (12 + 8.2 * Math.sin(a)),
                            (float) (12 + 10.5 * Math.cos(a)), (float) (12 + 10.5 * Math.sin(a)));
                }
                break;
            case LAMPS:
                path.addRect(4, 3, 20, 11, Path.Direction.CW);
                line(9.3f, 3, 9.3f, 11);
                line(14.7f, 3, 14.7f, 11);
                line(4, 7, 20, 7);
                line(12, 11, 12, 22);
                line(8, 22, 16, 22);
                break;
            case BACK:
                line(14, 5, 7, 12, 14, 19);
                break;
            default:
                // A signal: a dot that sends when seats are live, an empty ring when they are samples
                path.addCircle(12, 12, 4, Path.Direction.CW);
                path.addArc(3, 3, 21, 21, -45, 90);
                path.addArc(3, 3, 21, 21, 135, 90);
                break;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.translate(getWidth() / 2f - 12 * unit, getHeight() / 2f - 12 * unit);
        canvas.scale(unit, unit);
        canvas.drawPath(path, paint);
        if (!lit) return;
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        dot.setColor(0xFF3FE0A4);
        canvas.drawCircle(12, 12, 4.8f, dot);
    }
}
