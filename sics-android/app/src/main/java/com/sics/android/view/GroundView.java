package com.sics.android.view;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.LruCache;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandSection;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.CloudShade;
import com.sics.core.stadium.CricketBallPhysics;
import com.sics.core.stadium.StadiumCamera;
import com.sics.core.stadium.StadiumShot;
import com.sics.core.stadium.StadiumShots;
import com.sics.core.stadium.ViewScale;
import com.sics.core.text.DisplayText;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

/** The ground: pictures that move like a camera, with prices on the stands and marks on the seats. */
final class GroundView extends View {

    /** About 6.5 MB each. */
    private static final int KEPT = 14;
    private static final int AHEAD = 4;

    private final StadiumCamera camera = new StadiumCamera();
    private final ExecutorService loader = Executors.newFixedThreadPool(2);
    private final LruCache<String, Bitmap> pictures = new LruCache<>(KEPT);
    private final Set<String> loading = new HashSet<>();
    private final Map<String, List<Seat>> byStand = new LinkedHashMap<>();
    private final List<StandSection> stands = new ArrayList<>();
    private final Map<String, RectF> plates = new LinkedHashMap<>();
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cloud = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint shade = new Paint();
    private final RectF box = new RectF();
    private final Path stem = new Path();
    private final Matrix matrix = new Matrix();
    private final Skin skin;
    private final ScaleGestureDetector pinch;

    private Runnable onArrived = () -> {};
    private Consumer<StandSection> onStand = s -> {};
    private Consumer<Seat> onSeat = s -> {};
    interface SoftLayer { void draw(Shader shader, float opacity); }

    private final LruCache<String, BitmapShader> soft = new LruCache<>(48);
    private final Set<View> glasses = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<Long, Integer> scores = new HashMap<>();
    private final Paint ambient = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Matrix softPlace = new Matrix();
    private ToIntFunction<Seat> view = s -> 70;
    private Bitmap lastBase;
    private double right;
    private double bottom;
    private double rightWanted;
    private double bottomWanted;
    private double cover;
    private double coverWanted;
    private boolean placed;
    private Seat chosen;
    private int budget;
    private int top;
    private boolean underLights = true;
    private boolean redBall;
    private double six = -1.0;
    private long lastFrame;
    private float lastX;
    private float lastY;
    private float travelled;
    private boolean pinched;

    GroundView(Context context) {
        super(context);
        skin = new Skin(context, true);
        double[] dark = CloudShade.pattern();
        int[] pixels = new int[dark.length];
        for (int i = 0; i < pixels.length; i++) pixels[i] = Color.argb((int) Math.round(dark[i] * 255), 5, 13, 26);
        cloud.setShader(new BitmapShader(Bitmap.createBitmap(pixels, CloudShade.SIZE, CloudShade.SIZE,
                Bitmap.Config.ARGB_8888), Shader.TileMode.REPEAT, Shader.TileMode.MIRROR));
        pinch = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                camera.zoomBy(d.getScaleFactor());
                pinched = true;
                wake();
                return true;
            }
        });
        setContentDescription("The ground. Drag to walk round it, or choose a stand from the list below.");
    }

    StadiumCamera getCamera() { return camera; }
    void setOnArrived(Runnable r) { onArrived = r; }
    void setOnStand(Consumer<StandSection> c) { onStand = c; }
    void setOnSeat(Consumer<Seat> c) { onSeat = c; }
    /** Height of the bar lying over the picture. */
    void setTopCovered(int pixels) { top = pixels; invalidate(); }
    void setView(ToIntFunction<Seat> score) { view = score; }
    void addGlass(View v) { glasses.add(v); }

    /** How much lies outside the sharp picture: there the ground runs out into its own blurred colours. */
    void setRoom(int fromRight, int fromBottom, boolean covered) {
        rightWanted = fromRight;
        bottomWanted = fromBottom;
        coverWanted = covered ? 1.0 : 0.0;
        if (!placed && getWidth() > 0) {
            placed = true;
            right = rightWanted;
            bottom = bottomWanted;
            cover = coverWanted;
        }
        wake();
    }

    void setBudget(int most) { budget = most; invalidate(); }
    void setChosen(Seat seat) { chosen = seat; wake(); }
    void setRedBall(boolean red) { redBall = red; }
    void setUnderLights(boolean lights) {
        underLights = lights;
        scores.clear();
        wake();
    }
    boolean isSixFlying() { return six >= 0; }

    void setSixFlying(boolean flying) {
        six = flying ? 0.0 : -1.0;
        wake();
    }

    void setData(List<StandSection> all, List<Seat> seats) {
        stands.clear();
        stands.addAll(all);
        byStand.clear();
        scores.clear();
        for (Seat s : seats) byStand.computeIfAbsent(s.getStandCode(), k -> new ArrayList<>()).add(s);
        wake();
    }

    void wake() {
        lastFrame = 0L;
        invalidate();
    }

    void close() { loader.shutdownNow(); }

    // ------------------------------------------------------------------ pictures

    private Bitmap picture(StadiumShot shot) {
        String path = shot.picture(underLights);
        Bitmap b = pictures.get(path);
        if (b == null && loading.add(path)) {
            loader.execute(() -> {
                Bitmap made = null;
                try (InputStream in = GroundView.class.getResourceAsStream(path)) {
                    if (in != null) made = BitmapFactory.decodeStream(in);
                } catch (java.io.IOException ignored) {
                    // Drawn without it; asked for again on the next visit
                }
                Bitmap done = made;
                post(() -> {
                    loading.remove(path);
                    if (done == null) return;
                    pictures.put(path, done);
                    invalidate();
                });
            });
        }
        return b;
    }

    private int score(Seat seat) { return scores.computeIfAbsent(seat.getId(), id -> view.applyAsInt(seat)); }

    /** The blurred copy; read at once, being a few kilobytes. */
    private BitmapShader soft(StadiumShot shot) {
        String path = shot.softPicture(underLights);
        BitmapShader s = soft.get(path);
        if (s != null) return s;
        try (InputStream in = GroundView.class.getResourceAsStream(path)) {
            Bitmap b = in == null ? null : BitmapFactory.decodeStream(in);
            if (b == null) return null;
            s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            soft.put(path, s);
        } catch (java.io.IOException ignored) {
            // The tint alone still keeps words readable
        }
        return s;
    }

    /** The blurred picture lined up with the sharp one, for glass whose corner is this far from the ground's. */
    void eachSoft(float dx, float dy, SoftLayer draw) {
        for (StadiumCamera.Layer layer : camera.layers()) {
            BitmapShader s = soft(layer.getShot());
            if (s == null) continue;
            double[] r = place(layer);
            softPlace.setScale((float) (r[2] / 300.0), (float) (r[3] / 150.0));
            softPlace.postTranslate((float) r[0] + dx, (float) r[1] + dy);
            s.setLocalMatrix(softPlace);
            draw.draw(s, (float) layer.getOpacity());
        }
    }

    private double[] place(StadiumCamera.Layer layer) {
        double w = getWidth() - right;
        double h = getHeight() - bottom;
        return layer.place(w, h, w / 2.0, h / 2.0);
    }

    private boolean makeRoom(double seconds, boolean calm) {
        double dr = rightWanted - right;
        double db = bottomWanted - bottom;
        double dc = coverWanted - cover;
        if (dr == 0 && db == 0 && dc == 0) return false;
        double part = calm || Math.abs(dr) + Math.abs(db) < 1 && Math.abs(dc) < 0.01 ? 1.0 : 1.0 - Math.exp(-seconds * 7.0);
        right += dr * part;
        bottom += db * part;
        cover += dc * part;
        return true;
    }

    /** Past the sharp picture: its colours, blurred over the whole screen, under a wash of the day or the night. */
    private void drawAmbient(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        float fade = skin.dp(120);
        boolean side = right > 1.0;
        if (cover < 0.01 && !side && bottom < 1.0) return;
        int base = underLights ? 0x0B0D14 : 0xF6F8F7;
        float edge = (float) (side ? w - right : h - bottom);
        LinearGradient mask = side ? new LinearGradient(edge - fade, 0, edge, 0, 0x00FFFFFF, 0xFFFFFFFF, Shader.TileMode.CLAMP)
                : new LinearGradient(0, edge - fade, 0, edge, 0x00FFFFFF, 0xFFFFFFFF, Shader.TileMode.CLAMP);
        for (StadiumCamera.Layer layer : camera.layers()) {
            BitmapShader s = soft(layer.getShot());
            if (s == null) continue;
            float scale = Math.max(w / 300f, h / 150f);
            softPlace.setScale(scale, scale);
            softPlace.postTranslate((w - 300f * scale) / 2f, (h - 150f * scale) / 2f);
            s.setLocalMatrix(softPlace);
            ambient.setAlpha((int) Math.round(255 * layer.getOpacity()));
            ambient.setShader(new ComposeShader(s, mask, PorterDuff.Mode.DST_IN));
            canvas.drawRect(side ? edge - fade : 0, side ? 0 : edge - fade, w, h, ambient);
            if (cover > 0.01) {
                ambient.setShader(s);
                ambient.setAlpha((int) Math.round(255 * layer.getOpacity() * cover));
                canvas.drawRect(0, 0, w, h, ambient);
            }
        }
        int wash = underLights ? 0xB4 : 0xB0;
        ambient.setAlpha(255);
        ambient.setShader(side ? new LinearGradient(edge - fade, 0, edge, 0, base, wash << 24 | base, Shader.TileMode.CLAMP)
                : new LinearGradient(0, edge - fade, 0, edge, base, wash << 24 | base, Shader.TileMode.CLAMP));
        canvas.drawRect(side ? edge - fade : 0, side ? 0 : edge - fade, w, h, ambient);
        if (cover > 0.01) {
            canvas.save();
            if (side) canvas.clipRect(0, 0, edge, h);
            else canvas.clipRect(0, 0, w, edge);
            canvas.drawColor((int) (wash * cover) << 24 | base);
            canvas.restore();
        }
    }

    private void prepare() {
        if (camera.getMode() != CameraMode.OVERVIEW) return;
        List<StadiumShot> ring = StadiumShots.ring();
        int at = (int) Math.rint(camera.getRing());
        for (int d = 1; d <= AHEAD; d++) {
            picture(ring.get(Math.floorMod(at + d, ring.size())));
            picture(ring.get(Math.floorMod(at - d, ring.size())));
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        shade.setShader(new LinearGradient(0, 0, 0, Math.max(1, skin.dp(250)),
                new int[]{0xBF0A0E1E, 0x660A0E1E, 0x000A0E1E}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        double dt = lastFrame == 0L ? 0.0 : Math.min(0.1, (now - lastFrame) / 1000.0);
        lastFrame = now;
        boolean wasMoving = camera.isMoving();
        // Someone who turned animations off arrives at once
        boolean calm = !ValueAnimator.areAnimatorsEnabled();
        boolean moved = camera.step(calm && wasMoving ? 10.0 : dt);
        if (wasMoving && !camera.isMoving()) post(onArrived);
        boolean shifting = makeRoom(dt, calm);
        if (moved || shifting || wasMoving) for (View v : glasses) v.invalidate();

        canvas.drawColor(0xFF10121A);
        StadiumCamera.Layer[] layers = camera.layers();
        for (int i = 0; i < layers.length; i++) {
            Bitmap b = picture(layers[i].getShot());
            if (i == 0) {
                if (b == null) b = lastBase;
                else lastBase = b;
            }
            if (b == null) continue;
            double[] r = place(layers[i]);
            box.set((float) r[0], (float) r[1], (float) (r[0] + r[2]), (float) (r[1] + r[3]));
            image.setAlpha((int) Math.round(255 * layers[i].getOpacity()));
            canvas.drawBitmap(b, null, box, image);
        }
        CameraMode mode = camera.getMode();
        boolean clouds = !underLights && mode == CameraMode.OVERVIEW && !calm;
        if (clouds) {
            float scale = Math.max(getWidth(), getHeight()) * 1.6f / CloudShade.SIZE;
            matrix.setScale(scale, scale);
            matrix.postTranslate(now % 3_600_000L / 1000f * skin.dp(9), 0);
            cloud.getShader().setLocalMatrix(matrix);
            canvas.drawRect(0, 0, getWidth(), getHeight(), cloud);
        }
        // White words need it; in front of a block there are none
        shade.setAlpha(mode == CameraMode.BLOCK_SELECT || mode == CameraMode.FLY_TO_BLOCK ? 90 : underLights ? 255 : 205);
        if (cover < 0.99) canvas.drawRect(0, 0, getWidth(), getHeight(), shade);
        drawAmbient(canvas);
        if (cover > 0.5) {
            if (moved || shifting || camera.isMoving()) postInvalidateOnAnimation();
            else lastFrame = 0L;
            return;
        }
        canvas.save();
        canvas.clipRect(0f, 0f, (float) (getWidth() - right), (float) (getHeight() - bottom));
        if (mode == CameraMode.OVERVIEW) drawPlates(canvas);
        if (mode == CameraMode.BLOCK_SELECT) drawSeats(canvas);
        if (six >= 0 && !camera.isMoving()) {
            six += dt;
            drawSix(canvas);
        }
        canvas.restore();
        if (moved || shifting || camera.isMoving() || six >= 0) {
            postInvalidateOnAnimation();
        } else {
            prepare();
            if (clouds) postInvalidateDelayed(33L);
            else lastFrame = 0L;
        }
    }

    // ------------------------------------------------------------------ marks

    private double[] locate(double x, double y, double z) {
        StadiumCamera.Layer[] all = camera.layers();
        StadiumCamera.Layer layer = all[camera.getMode() == CameraMode.OVERVIEW ? all.length - 1 : 0];
        double[] p = layer.getShot().project(x, y, z);
        if (p == null) return null;
        double[] r = place(layer);
        return new double[]{r[0] + p[0] * r[2], r[1] + p[1] * r[3], p[2] * r[3]};
    }

    private void drawPlates(Canvas canvas) {
        plates.clear();
        paint.setTypeface(skin.bold);
        paint.setTextSize(skin.dp(14));
        paint.setTextAlign(Paint.Align.LEFT);
        float h = skin.dp(28);
        for (StandSection stand : stands) {
            List<Seat> seats = byStand.get(stand.getCode());
            if (seats == null) continue;
            double x = 0;
            double y = 0;
            double z = 0;
            int sum = 0;
            for (Seat s : seats) {
                sum += score(s);
                x += s.getPosX() / seats.size();
                y += s.getPosY() / seats.size();
                z += s.getPosZ() / seats.size();
            }
            double[] p = locate(x, y, z);
            // A stand past the edge of the screen is on the shelf below, and comes round with a drag
            if (p == null || p[0] < -skin.dp(16) || p[0] > getWidth() - right + skin.dp(16)) continue;
            String price = DisplayText.taka(stand.getPriceBdt());
            float w = paint.measureText(price) + skin.dp(36);
            float left = (float) Math.max(skin.dp(6), Math.min(getWidth() - right - w - skin.dp(6), p[0] - w / 2));
            float low = (float) Math.max(top + h + skin.dp(4), Math.min(getHeight() - bottom - skin.dp(14), p[1] - skin.dp(9)));
            RectF plate = new RectF(left, low - h, left + w, low);
            for (int tries = 0; tries < 12; tries++) {
                RectF hit = null;
                for (RectF other : plates.values()) if (RectF.intersects(other, plate)) hit = other;
                if (hit == null) break;
                plate.offset(0, hit.bottom + skin.dp(3) - plate.top);
            }
            plates.put(stand.getCode(), plate);
            boolean over = budget > 0 && stand.getPriceBdt() > budget;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(over ? 0x66110F20 : 0xE0110F20);
            canvas.drawRoundRect(plate, h / 2, h / 2, paint);
            if (plate.bottom <= p[1]) {
                float mid = Math.max(plate.left + skin.dp(10), Math.min(plate.right - skin.dp(10), (float) p[0]));
                stem.rewind();
                stem.moveTo(mid - skin.dp(5), plate.bottom - 1);
                stem.lineTo(mid + skin.dp(5), plate.bottom - 1);
                stem.lineTo(mid, plate.bottom + skin.dp(6));
                stem.close();
                canvas.drawPath(stem, paint);
            }
            paint.setColor((over ? 0x80000000 : 0xFF000000) | ViewScale.colour(Math.round(sum / (float) seats.size())));
            canvas.drawCircle(plate.left + skin.dp(15), plate.centerY(), skin.dp(5), paint);
            paint.setColor(over ? 0x99FFFFFF : 0xFFFFFFFF);
            canvas.drawText(price, plate.left + skin.dp(25), plate.centerY() + skin.dp(5), paint);
        }
    }

    private void drawSeats(Canvas canvas) {
        StadiumShot shot = camera.currentShot();
        List<Seat> seats = byStand.get(shot.getStandCode());
        if (seats == null) return;
        for (Seat s : seats) {
            double[] p = locate(s.getPosX(), s.getPosY() + 0.12, s.getPosZ());
            if (p == null) continue;
            boolean here = s.getBlockLabel().equals(shot.getBlockLabel());
            float r = (float) Math.max(skin.dp(3), Math.min(skin.dp(9), p[2] * 0.17)) * (here ? 1f : 0.7f);
            float x = (float) p[0];
            float y = (float) p[1];
            if (s.getStatus() != SeatStatus.AVAILABLE) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(skin.dp(1.3), r * 0.45f));
                paint.setColor(here ? 0xD9101317 : 0x80101317);
                canvas.drawLine(x - r * 0.7f, y - r * 0.7f, x + r * 0.7f, y + r * 0.7f, paint);
                canvas.drawLine(x - r * 0.7f, y + r * 0.7f, x + r * 0.7f, y - r * 0.7f, paint);
                continue;
            }
            dot(canvas, x, y, r, here ? 0xFFFFFFFF : 0x99FFFFFF);
            paint.setColor((here ? 0xFF000000 : 0xB0000000) | ViewScale.colour(score(s)));
            canvas.drawCircle(x, y, r * 0.72f, paint);
        }
        if (chosen == null) return;
        double[] p = locate(chosen.getPosX(), chosen.getPosY() + 0.12, chosen.getPosZ());
        if (p == null) return;
        float r = (float) Math.max(skin.dp(9), Math.min(skin.dp(15), p[2] * 0.27));
        dot(canvas, (float) p[0], (float) p[1], r, Color.WHITE);
        paint.setColor(Skin.CHOSEN);
        canvas.drawCircle((float) p[0], (float) p[1], r - skin.dp(2.5), paint);
    }

    private void dot(Canvas canvas, float x, float y, float r, int colour) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x60000000);
        canvas.drawCircle(x, y + skin.dp(0.8), r + skin.dp(1.2), paint);
        paint.setColor(colour);
        canvas.drawCircle(x, y, r, paint);
    }

    private void drawSix(Canvas canvas) {
        double tx = chosen != null ? chosen.getPosX() : 22.0;
        double tz = chosen != null ? chosen.getPosZ() : 78.0;
        for (int i = 16; i >= 0; i--) {
            double at = six % CricketBallPhysics.CYCLE_DURATION_SEC - i * 0.035;
            if (at < 0) continue;
            double[] w = CricketBallPhysics.sampleBallPosition(at, tx, tz);
            double[] p = locate(w[0], w[1], w[2]);
            if (p == null) continue;
            float r = (float) (Math.max(skin.dp(i == 0 ? 3.5 : 1.8), Math.min(skin.dp(22), p[2] * 0.13)) * (1.0 - i * 0.045));
            int alpha = i == 0 ? 255 : (int) (107 * (1.0 - i / 17.0));
            int colour = ((redBall ? 0xC2203A : 0xFFFFFF)) | alpha << 24;
            if (i == 0) {
                dot(canvas, (float) p[0], (float) p[1], r, colour);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(colour);
                canvas.drawCircle((float) p[0], (float) p[1], r, paint);
            }
        }
    }

    // ------------------------------------------------------------------ fingers

    @Override
    @SuppressLint("ClickableViewAccessibility")
    public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                travelled = 0f;
                pinched = false;
                camera.setDragged(true);
                break;
            case MotionEvent.ACTION_MOVE:
                if (e.getPointerCount() == 1 && !pinched) {
                    float dx = e.getX() - lastX;
                    float dy = e.getY() - lastY;
                    travelled += (float) Math.hypot(dx, dy);
                    if (travelled > skin.dp(8)) {
                        double h = Math.max(getHeight() - bottom, (getWidth() - right) / StadiumShot.ASPECT);
                        boolean ring = camera.getMode() == CameraMode.OVERVIEW && camera.getZoom() < 1.05;
                        camera.drag(ring ? dx / getWidth() * 0.75 : dx / (h * StadiumShot.ASPECT), dy / h);
                        invalidate();
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
                camera.setDragged(false);
                if (travelled <= skin.dp(8) && !pinched && !camera.isMoving()) tap(e.getX(), e.getY());
                wake();
                break;
            case MotionEvent.ACTION_CANCEL:
                camera.setDragged(false);
                wake();
                break;
            default:
                break;
        }
        lastX = e.getX();
        lastY = e.getY();
        return true;
    }

    private void tap(float x, float y) {
        if (camera.getMode() == CameraMode.OVERVIEW) {
            String code = null;
            for (Map.Entry<String, RectF> e : plates.entrySet()) {
                RectF r = e.getValue();
                if (x > r.left - skin.dp(5) && x < r.right + skin.dp(5) && y > r.top - skin.dp(8) && y < r.bottom + skin.dp(8)) {
                    code = e.getKey();
                }
            }
            if (code == null) {
                Seat near = nearest(null, x, y);
                if (near != null) code = near.getStandCode();
            }
            for (StandSection s : stands) if (s.getCode().equals(code)) onStand.accept(s);
        } else if (camera.getMode() == CameraMode.BLOCK_SELECT) {
            Seat near = nearest(camera.currentShot().getStandCode(), x, y);
            if (near != null) onSeat.accept(near);
        }
    }

    /** The free seat closest to the finger, or any seat when no stand is given. */
    private Seat nearest(String standCode, float x, float y) {
        Seat best = null;
        double within = skin.dp(24) * camera.getZoom();
        for (Map.Entry<String, List<Seat>> e : byStand.entrySet()) {
            if (standCode != null && !standCode.equals(e.getKey())) continue;
            for (Seat s : e.getValue()) {
                if (standCode != null && s.getStatus() != SeatStatus.AVAILABLE) continue;
                double[] p = locate(s.getPosX(), s.getPosY(), s.getPosZ());
                if (p == null) continue;
                double d = Math.hypot(p[0] - x, p[1] - y);
                if (d < within) {
                    within = d;
                    best = s;
                }
            }
        }
        return best;
    }
}
