package com.sics.android.view;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.stadium.StadiumShots;
import com.sics.core.text.DisplayText;

/** The ticket itself: what you will see on top, then the seat, and a stub that fills in as you type. */
@SuppressLint("ViewConstructor")
final class TicketView extends LinearLayout {

    private final Skin skin;
    private final LinearLayout stub;
    private final TextView holder;
    private final TextView reference;
    private final Path outline = new Path();
    private final Paint tear = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float light = -1f;

    TicketView(Skin skin, Thumbnails pictures, MatchEvent match, Seat seat, double photoDp) {
        super(skin.context);
        this.skin = skin;
        setOrientation(VERTICAL);
        setWillNotDraw(false);

        FrameLayout top = new FrameLayout(skin.context);
        ImageView photo = new ImageView(skin.context);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pictures.into(photo, StadiumShots.fromBlock(seat.getBlockLabel()), !skin.day, 2);
        top.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        View dusk = new View(skin.context);
        dusk.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x1A0C0A1C, 0x1A0C0A1C, 0xD90C0A1C}));
        top.addView(dusk, new FrameLayout.LayoutParams(-1, -1));
        TextView teams = skin.label(DisplayText.teams(match).replace(" v ", "\nv "), 29, skin.board, 0xFFFFFFFF);
        teams.setPadding(skin.dp(20), 0, skin.dp(20), skin.dp(12));
        top.addView(teams, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        addView(top, new LayoutParams(-1, skin.dp(photoDp)));

        LinearLayout middle = new LinearLayout(skin.context);
        middle.setOrientation(VERTICAL);
        middle.setBackgroundColor(0xFFFFFFFF);
        middle.setPadding(skin.dp(20), skin.dp(15), skin.dp(20), skin.dp(18));
        middle.addView(skin.label(DisplayText.standName(seat.getStandName()), 16, skin.bold, Skin.NIGHT_INK));
        middle.addView(skin.label(DisplayText.dateAndTime(match), 14, skin.text, 0xFF555A70));
        LinearLayout numbers = new LinearLayout(skin.context);
        numbers.setPadding(0, skin.dp(12), 0, 0);
        numbers.addView(figure("Block", seat.getBlockLabel()));
        numbers.addView(figure("Row", seat.getRowLabel()));
        numbers.addView(figure("Seat", String.valueOf(seat.getSeatNumber())));
        middle.addView(numbers);
        addView(middle, new LayoutParams(-1, -2));

        stub = new LinearLayout(skin.context);
        stub.setGravity(Gravity.CENTER_VERTICAL);
        stub.setPadding(skin.dp(20), skin.dp(16), skin.dp(20), skin.dp(16));
        stub.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{Skin.CORAL, Skin.AMBER}));
        LinearLayout who = new LinearLayout(skin.context);
        who.setOrientation(VERTICAL);
        holder = skin.label("", 17, skin.bold, Skin.ON_CTA);
        holder.setSingleLine();
        holder.setEllipsize(android.text.TextUtils.TruncateAt.END);
        reference = skin.label("Not reserved yet", 14, skin.text, Skin.ON_CTA);
        who.addView(holder);
        who.addView(reference);
        stub.addView(who, new LayoutParams(0, -2, 1f));
        stub.addView(skin.label(DisplayText.taka(seat.getPriceBdt()), 29, skin.board, Skin.ON_CTA));
        addView(stub, new LayoutParams(-1, -2));

        tear.setStrokeWidth(skin.dp(1.6));
        tear.setStrokeCap(Paint.Cap.ROUND);
        tear.setColor(0xFFA9ADBD);
        setHolder("");
    }

    private View figure(String caption, String value) {
        LinearLayout box = new LinearLayout(skin.context);
        box.setOrientation(VERTICAL);
        box.setPadding(0, 0, skin.dp(26), 0);
        box.addView(skin.label(value, 36, skin.board, Skin.NIGHT_INK));
        box.addView(skin.label(caption, 14, skin.text, 0xFF555A70));
        return box;
    }

    void setHolder(String name) {
        String n = name.trim();
        holder.setText(n.isEmpty() ? "Your name" : n);
        holder.setAlpha(n.isEmpty() ? 0.6f : 1f);
    }

    void setReference(String words) {
        reference.setText(words);
        reference.setTypeface(skin.bold);
        reference.setTextIsSelectable(true);
    }

    /** It becomes real: light runs across it once. */
    void celebrate() {
        setScaleX(0.95f);
        setScaleY(0.95f);
        animate().scaleX(1f).scaleY(1f).setDuration(520).setInterpolator(new OvershootInterpolator(2.4f));
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f).setDuration(1100);
        a.setInterpolator(new AccelerateDecelerateInterpolator());
        a.addUpdateListener(v -> {
            light = (float) v.getAnimatedValue();
            invalidate();
        });
        a.start();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        float w = getWidth();
        float h = getHeight();
        float corner = skin.dp(26);
        float bite = skin.dp(11);
        outline.rewind();
        outline.addRoundRect(0, 0, w, h, corner, corner, Path.Direction.CW);
        Path bites = new Path();
        bites.addCircle(0, stub.getTop(), bite, Path.Direction.CW);
        bites.addCircle(w, stub.getTop(), bite, Path.Direction.CW);
        outline.op(bites, Path.Op.DIFFERENCE);
        sheen.setShader(new LinearGradient(-w * 0.28f, 0, w * 0.28f, w * 0.16f, new int[]{0x00FFFFFF, 0xC0FFFFFF, 0x00FFFFFF},
                null, Shader.TileMode.CLAMP));
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        int saved = canvas.save();
        canvas.clipPath(outline);
        super.dispatchDraw(canvas);
        for (float x = skin.dp(20); x < getWidth() - skin.dp(18); x += skin.dp(7)) canvas.drawPoint(x, stub.getTop(), tear);
        if (light > 0f && light < 1f) {
            float at = -getWidth() * 0.6f + light * getWidth() * 2.2f;
            canvas.translate(at, 0);
            canvas.drawRect(-getWidth(), 0, getWidth(), getHeight(), sheen);
        }
        canvas.restoreToCount(saved);
    }
}
