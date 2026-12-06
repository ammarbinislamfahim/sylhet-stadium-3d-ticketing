package com.sics.android.view;

import android.content.Context;
import android.opengl.GLSurfaceView;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;

import com.sics.core.model.Seat;

/** Touch-enabled OpenGL ES 2.0 surface supporting orbit, pinch-zoom, 360 sightline pan, and tap picking. */
public final class StadiumGLSurfaceView extends GLSurfaceView {

    public interface SeatPickedListener {
        void onSeatPicked(Seat seat);
    }

    private final StadiumGLRenderer renderer;
    private final ScaleGestureDetector scaleDetector;
    private SeatPickedListener seatPickedListener;
    private float downX;
    private float downY;
    private float lastX;
    private float lastY;
    private boolean moved;

    public StadiumGLSurfaceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setEGLContextClientVersion(2);
        this.renderer = new StadiumGLRenderer();
        setRenderer(renderer);
        setRenderMode(RENDERMODE_CONTINUOUSLY);

        this.scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                renderer.onZoom(detector.getScaleFactor());
                return true;
            }
        });
    }

    public StadiumGLRenderer getRenderer() {
        return renderer;
    }

    public void setSeatPickedListener(SeatPickedListener listener) {
        this.seatPickedListener = listener;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        if (event.getPointerCount() > 1) {
            moved = true;
            return true;
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                lastX = downX;
                lastY = downY;
                moved = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getX() - lastX;
                float dy = event.getY() - lastY;
                lastX = event.getX();
                lastY = event.getY();
                if (Math.hypot(event.getX() - downX, event.getY() - downY) > 12.0) {
                    moved = true;
                    renderer.onDrag(dx, dy);
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (!moved && seatPickedListener != null) {
                    Seat picked = renderer.pickSeatAt(event.getX(), event.getY());
                    if (picked != null) {
                        seatPickedListener.onSeatPicked(picked);
                    }
                }
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }
}
