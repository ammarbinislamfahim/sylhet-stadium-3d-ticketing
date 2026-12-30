package com.sics.android.view;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import androidx.core.content.res.ResourcesCompat;

import com.sics.android.R;

/**
 * Colours and type, the same as on the desktop: clear glass by day, dark aubergine under the floodlights. Coral to
 * amber is only for the next step; violet to lime (ViewScale) only ever means how good a view is.
 */
final class Skin {

    static final int CORAL = 0xFFFF5C49;
    static final int AMBER = 0xFFFFAE42;
    static final int CHOSEN = 0xFFFF4D3D;
    static final int ON_CTA = 0xFF2A0B05;
    static final int NIGHT_INK = 0xFF12142A;

    final Context context;
    final boolean day;
    final int tint;
    final int tile;
    final int rimTop;
    final int rimLow;
    final int well;
    final int raised;
    final int rail;
    final int edge;
    final int ink;
    final int quiet;
    final int wrong;
    final int floor;
    final Typeface board;
    final Typeface text;
    final Typeface bold;
    private final float density;

    Skin(Context context, boolean day) {
        this.context = context;
        this.day = day;
        tint = day ? 0xBDFFFFFF : 0xA8131022;
        tile = day ? 0xB3FFFFFF : 0x1FFFFFFF;
        rimTop = day ? 0xFAFFFFFF : 0x6BFFFFFF;
        rimLow = day ? 0x6BFFFFFF : 0x12FFFFFF;
        well = day ? 0x13121426 : 0x1AFFFFFF;
        raised = day ? 0xFFFFFFFF : 0x3BFFFFFF;
        rail = day ? 0x2B121426 : 0x3DFFFFFF;
        edge = day ? 0xFF747889 : 0xFF9A98AD;
        ink = day ? NIGHT_INK : 0xFFFFFFFF;
        quiet = day ? 0xFF454A60 : 0xFFCBC9DA;
        wrong = day ? 0xFFA8132C : 0xFFFF9D9D;
        floor = day ? 0xFFF6F8F7 : 0xFF0B0D14;
        board = ResourcesCompat.getFont(context, R.font.sics_board);
        text = ResourcesCompat.getFont(context, R.font.sics_text);
        bold = ResourcesCompat.getFont(context, R.font.sics_text_bold);
        density = context.getResources().getDisplayMetrics().density;
    }

    int dp(double v) {
        return (int) Math.round(v * density);
    }

    TextView label(CharSequence words, double sp, Typeface face, int colour) {
        TextView t = new TextView(context);
        t.setText(words);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, (float) sp);
        t.setTypeface(face);
        t.setTextColor(colour);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0, face == board ? 0.86f : 1.08f);
        return t;
    }

    TextView strong(CharSequence words) { return label(words, 16, bold, ink); }
    TextView small(CharSequence words) { return label(words, 14, text, quiet); }
    TextView title(CharSequence words) { return label(words, 42, board, ink); }

    static GradientDrawable rounded(int colour, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(colour);
        d.setCornerRadius(radius);
        return d;
    }

    private static Drawable pressable(Drawable face, float radius, int ripple) {
        return new RippleDrawable(ColorStateList.valueOf((ripple & 0xFFFFFF) | 0x33000000), face, rounded(0xFFFFFFFF, radius));
    }

    /** Answers a finger or the focus in the shape of the thing itself. */
    Drawable touch(double radiusDp, int colour) {
        return new RippleDrawable(ColorStateList.valueOf((colour & 0xFFFFFF) | 0x33000000), null, rounded(0xFFFFFFFF, dp(radiusDp)));
    }

    Drawable pressable(int colour, double radiusDp) {
        return pressable(rounded(colour, dp(radiusDp)), dp(radiusDp), ink);
    }

    /** A light rim, brightest at the top as if lit from above, round a clear face. */
    static Drawable rimmed(int fill, int rimTop, int rimLow, float radius, int thickness) {
        return new LayerDrawable(new Drawable[]{rounded(fill, radius), new Rim(rimTop, rimLow, radius, thickness)});
    }

    /** A tile on the blurred part of the ground. */
    Drawable tile(double radiusDp) {
        return rimmed(tile, rimTop, rimLow, dp(radiusDp), Math.max(1, dp(1)));
    }

    /** A pressable label at least 48 dp high. */
    private TextView button(CharSequence words, double sp, int colour, Drawable face, Runnable action) {
        TextView t = label(words, sp, bold, colour);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(52));
        t.setPadding(dp(20), dp(4), dp(20), dp(5));
        t.setBackground(face);
        t.setOnClickListener(v -> action.run());
        asButton(t);
        return t;
    }

    /** The next step. */
    TextView cta(CharSequence words, Runnable action) {
        GradientDrawable on = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{CORAL, AMBER});
        on.setCornerRadius(dp(27));
        StateListDrawable face = new StateListDrawable();
        face.addState(new int[]{-android.R.attr.state_enabled}, rounded(day ? 0xFFD9DBE2 : 0xFF3A3850, dp(27)));
        face.addState(new int[]{}, on);
        TextView t = button(words, 17, ON_CTA, pressable(face, dp(27), 0xFFFFFFFF), action);
        t.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}}, new int[]{ink, ON_CTA}));
        t.setMinHeight(dp(54));
        press(t);
        return t;
    }

    TextView ghost(CharSequence words, Runnable action) {
        TextView t = button(words, 16, ink, pressable(well, 26), action);
        press(t);
        return t;
    }

    /** Gives a little under the finger. */
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    static void press(View v) {
        v.setOnTouchListener((view, e) -> {
            int what = e.getActionMasked();
            if (what == android.view.MotionEvent.ACTION_DOWN) view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90);
            else if (what == android.view.MotionEvent.ACTION_UP || what == android.view.MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(320)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(3f));
            }
            return false;
        });
    }

    static void asButton(View v) {
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
    }
}
