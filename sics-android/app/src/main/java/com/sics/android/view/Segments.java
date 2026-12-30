package com.sics.android.view;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.view.Gravity;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.HashMap;
import java.util.Map;

/** Choices side by side with one marker, which slides from where it was the last time these were shown. */
@SuppressLint("ViewConstructor")
final class Segments extends FrameLayout {

    private static final Map<String, float[]> LAST = new HashMap<>();
    private final String name;
    private final View marker;
    private final LinearLayout row;
    private View chosen;

    Segments(Skin skin, String name) {
        super(skin.context);
        this.name = name;
        marker = new View(skin.context);
        marker.setBackground(Skin.rounded(skin.raised, skin.dp(21)));
        addView(marker, new LayoutParams(1, 1));
        row = new LinearLayout(skin.context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row, new LayoutParams(-1, -2));
        int in = skin.dp(4);
        setPadding(in, in, in, in);
    }

    void add(View choice, boolean on, boolean equalWidth, Runnable action) {
        choice.setSelected(on);
        choice.setOnClickListener(v -> {
            if (!on) action.run();
        });
        Skin.asButton(choice);
        if (on) chosen = choice;
        row.addView(choice, equalWidth ? new LinearLayout.LayoutParams(0, -2, 1f) : new LinearLayout.LayoutParams(-2, -2));
    }

    View getChosen() { return chosen; }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        marker.setVisibility(chosen == null ? INVISIBLE : VISIBLE);
        if (chosen == null) return;
        float x = row.getLeft() + chosen.getLeft();
        float w = chosen.getWidth();
        float[] from = LAST.put(name, new float[]{x, w});
        if (from == null || from[0] == x && from[1] == w) {
            place(x, w);
            return;
        }
        place(from[0], from[1]);
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f).setDuration(380);
        a.setInterpolator(new OvershootInterpolator(1.1f));
        a.addUpdateListener(v -> {
            float at = (float) v.getAnimatedValue();
            place(from[0] + (x - from[0]) * at, from[1] + (w - from[1]) * at);
        });
        a.start();
    }

    private void place(float x, float w) {
        marker.layout(Math.round(x), row.getTop(), Math.round(x + w), row.getBottom());
    }
}
