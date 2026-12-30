package com.sics.android.view;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

import com.sics.core.model.Seat;
import com.sics.core.stadium.ViewScale;

/** The ground from straight above, with what the chosen seat looks across. North is at the top. */
@SuppressLint("ViewConstructor")
final class GroundPlan extends View {

    private static final float REACH = 104f;
    private final Skin skin;
    private final Seat seat;
    private final int colour;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wedge = new Path();

    GroundPlan(Skin skin, Seat seat, int score) {
        super(skin.context);
        this.skin = skin;
        this.seat = seat;
        this.colour = ViewScale.colour(score);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float k = Math.min(getWidth(), getHeight()) / 2f / REACH;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        fill(skin.day ? 0xFF5FB565 : 0xFF1F5A34);
        canvas.drawOval(cx - 63 * k, cy - 58 * k, cx + 63 * k, cy + 58 * k, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(skin.dp(1.3));
        paint.setColor(skin.day ? 0xD9FFFFFF : 0x8CFFFFFF);
        canvas.drawOval(cx - 60 * k, cy - 55 * k, cx + 60 * k, cy + 55 * k, paint);
        fill(skin.day ? 0xFFECDCAE : 0xFFCBB98D);
        canvas.drawRect(cx - 2.6f * k, cy - 11 * k, cx + 2.6f * k, cy + 11 * k, paint);
        float sx = (float) (cx + seat.getPosX() * k);
        float sy = (float) (cy + seat.getPosZ() * k);
        double angle = Math.atan2(cy - sy, cx - sx);
        double far = Math.hypot(cx - sx, cy - sy) + 34 * k;
        wedge.rewind();
        wedge.moveTo(sx, sy);
        wedge.lineTo((float) (sx + Math.cos(angle - 0.36) * far), (float) (sy + Math.sin(angle - 0.36) * far));
        wedge.lineTo((float) (sx + Math.cos(angle + 0.36) * far), (float) (sy + Math.sin(angle + 0.36) * far));
        wedge.close();
        paint.setShader(new LinearGradient(sx, sy, (float) (sx + Math.cos(angle) * far), (float) (sy + Math.sin(angle) * far),
                0xD9000000 | colour, colour, Shader.TileMode.CLAMP));
        canvas.drawPath(wedge, paint);
        paint.setShader(null);
        fill(0xFFFFFFFF);
        canvas.drawCircle(sx, sy, skin.dp(6.5), paint);
        fill(Skin.CHOSEN);
        canvas.drawCircle(sx, sy, skin.dp(4.5), paint);
    }

    private void fill(int c) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(c);
    }
}
