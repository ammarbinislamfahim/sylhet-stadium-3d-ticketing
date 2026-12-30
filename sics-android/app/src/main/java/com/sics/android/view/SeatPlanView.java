package com.sics.android.view;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.stadium.ViewScale;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

/** One block of a stand from above, front row at the bottom, every free seat in the colour of its view. A finger picks the nearest free seat. */
@SuppressLint("ViewConstructor")
final class SeatPlanView extends View {

    private final Skin skin;
    private final Consumer<Seat> onPick;
    private final ToIntFunction<Seat> view;
    private final List<List<Seat>> rows = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final int columns;
    private Seat chosen;
    private float downX;
    private float downY;

    SeatPlanView(Context context, Skin skin, List<Seat> block, Seat chosen,
                 Consumer<Seat> onPick, ToIntFunction<Seat> view) {
        super(context);
        this.skin = skin;
        this.onPick = onPick;
        this.view = view;
        this.chosen = chosen;
        Map<String, List<Seat>> byRow = new LinkedHashMap<>();
        for (Seat s : block) byRow.computeIfAbsent(s.getRowLabel(), k -> new ArrayList<>()).add(s);
        rows.addAll(byRow.values());
        int most = 1;
        for (List<Seat> row : rows) most = Math.max(most, row.size());
        columns = most;
        setFocusable(true);
        describe();
    }

    void setChosen(Seat seat) {
        chosen = seat;
        describe();
        invalidate();
    }

    private void describe() {
        setContentDescription(chosen == null ? "Seat plan. Swipe up or down with TalkBack to choose a seat."
                : "Row " + chosen.getRowLabel() + ", seat " + chosen.getSeatNumber() + " chosen");
    }

    private float letters() { return skin.dp(24); }

    private float cell(int width) {
        return Math.min(skin.dp(38), (width - letters()) / columns);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, Math.round(cell(w) * rows.size()));
    }

    private float left() {
        return letters() + Math.max(0, (getWidth() - letters() - cell(getWidth()) * columns) / 2f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cell = cell(getWidth());
        float gap = skin.dp(1.6);
        paint.setTypeface(skin.text);
        paint.setTextSize(skin.dp(13));
        for (int r = 0; r < rows.size(); r++) {
            float y = (rows.size() - 1 - r) * cell;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(skin.quiet);
            canvas.drawText(rows.get(r).get(0).getRowLabel(), 0, y + cell / 2 + skin.dp(4.5), paint);
            for (int c = 0; c < rows.get(r).size(); c++) {
                Seat s = rows.get(r).get(c);
                float x = left() + c * cell;
                box.set(x + gap, y + gap, x + cell - gap, y + cell - gap);
                boolean mine = chosen != null && chosen.getId() == s.getId();
                float round = cell * 0.26f;
                paint.setColor(mine ? Skin.CHOSEN : s.getStatus() != SeatStatus.AVAILABLE ? skin.well
                        : 0xFF000000 | ViewScale.colour(view.applyAsInt(s)));
                canvas.drawRoundRect(box, round, round, paint);
                if (mine) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(skin.dp(2.5));
                    paint.setColor(skin.ink);
                    canvas.drawRoundRect(box, round, round, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
            }
        }
    }

    @Override
    @SuppressLint("ClickableViewAccessibility")
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = e.getX();
            downY = e.getY();
            return true;
        }
        if (e.getActionMasked() == MotionEvent.ACTION_UP
                && Math.hypot(e.getX() - downX, e.getY() - downY) < skin.dp(12)) {
            Seat best = null;
            float cell = cell(getWidth());
            double nearest = Math.max(cell * 1.1, skin.dp(24));
            for (int r = 0; r < rows.size(); r++) {
                for (int c = 0; c < rows.get(r).size(); c++) {
                    if (rows.get(r).get(c).getStatus() != SeatStatus.AVAILABLE) continue;
                    double d = Math.hypot(left() + (c + 0.5) * cell - e.getX(),
                            (rows.size() - 0.5 - r) * cell - e.getY());
                    if (d < nearest) {
                        nearest = d;
                        best = rows.get(r).get(c);
                    }
                }
            }
            if (best != null) onPick.accept(best);
        }
        return true;
    }

    // One control for TalkBack: scrolling it walks through the free seats
    @Override
    public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.SeekBar");
        info.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
        info.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
    }

    @Override
    public boolean performAccessibilityAction(int action, android.os.Bundle args) {
        int step = action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1
                : action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD ? -1 : 0;
        if (step == 0) return super.performAccessibilityAction(action, args);
        List<Seat> free = new ArrayList<>();
        for (List<Seat> row : rows) for (Seat s : row) if (s.getStatus() == SeatStatus.AVAILABLE) free.add(s);
        if (free.isEmpty()) return false;
        int at = -1;
        for (int i = 0; i < free.size(); i++) if (chosen != null && free.get(i).getId() == chosen.getId()) at = i;
        onPick.accept(free.get(Math.max(0, Math.min(free.size() - 1, at + step))));
        return true;
    }
}
