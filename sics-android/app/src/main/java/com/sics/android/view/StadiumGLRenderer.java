package com.sics.android.view;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandCategory;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.CameraPose;
import com.sics.core.stadium.SplineCameraMath;
import com.sics.core.stadium.SylhetStadiumBlueprint;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * OpenGL ES 2.0 3D renderer for Sylhet International Cricket Stadium (SICS) on Android.
 */
public final class StadiumGLRenderer implements GLSurfaceView.Renderer {

    private static final String VERTEX_SHADER =
            "uniform mat4 uMVPMatrix;\n" +
            "attribute vec3 aPosition;\n" +
            "attribute vec3 aColor;\n" +
            "varying vec3 vColor;\n" +
            "void main() {\n" +
            "  vColor = aColor;\n" +
            "  gl_Position = uMVPMatrix * vec4(aPosition, 1.0);\n" +
            "}\n";

    private static final String FRAGMENT_SHADER =
            "precision mediump float;\n" +
            "varying vec3 vColor;\n" +
            "void main() {\n" +
            "  gl_FragColor = vec4(vColor, 1.0);\n" +
            "}\n";

    private static final int FLOATS_PER_VERTEX = 6;
    private static final int STRIDE_BYTES = FLOATS_PER_VERTEX * 4;
    private static final double FLY_DURATION = 1.5;

    public interface CameraStateListener {
        void onCameraModeChanged(CameraMode mode);
    }

    private final float[] projMatrix = new float[16];
    private final float[] viewMatrix = new float[16];
    private final float[] mvpMatrix = new float[16];

    private int program;
    private int posHandle;
    private int colorHandle;
    private int mvpHandle;

    private FloatBuffer staticBuffer;
    private int staticVertexCount;
    private volatile FloatBuffer seatBuffer;
    private volatile int seatVertexCount;

    private List<Seat> seats = new ArrayList<>();
    private Seat selectedSeat;
    private boolean nightMode = false;
    private int viewportWidth = 1;
    private int viewportHeight = 1;

    private CameraMode cameraMode = CameraMode.OVERVIEW;
    private CameraPose startPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private CameraPose targetPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private CameraPose currentPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private double flyElapsed = 0.0;
    private long lastTimeNs = 0L;
    private double overviewYawDeg = 0.0;
    private double overviewPitchDeg = -51.5;
    private double overviewDist = 185.0;

    private CameraStateListener cameraListener;

    public void setCameraStateListener(CameraStateListener listener) {
        this.cameraListener = listener;
    }

    public synchronized void setNightMode(boolean nightMode) {
        this.nightMode = nightMode;
    }

    public synchronized void updateSeats(List<Seat> newSeats, Seat selected) {
        this.seats = new ArrayList<>(newSeats);
        this.selectedSeat = selected;
        rebuildSeatMesh();
    }

    public synchronized void flyToSeat(Seat seat) {
        this.selectedSeat = seat;
        rebuildSeatMesh();
        if (seat != null) {
            this.startPose = currentPose;
            this.targetPose = SplineCameraMath.seatFirstPersonPose(seat.getPosX(), seat.getPosY(), seat.getPosZ());
            this.flyElapsed = 0.0;
            this.cameraMode = CameraMode.FLY_TO_ROW;
            notifyMode();
        }
    }

    public synchronized void flyToOverview() {
        this.startPose = currentPose;
        this.targetPose = computeOverviewPose();
        this.flyElapsed = 0.0;
        this.cameraMode = CameraMode.FLY_TO_OVERVIEW;
        notifyMode();
    }

    public synchronized void onDrag(float dx, float dy) {
        if (cameraMode == CameraMode.OVERVIEW) {
            overviewYawDeg = SplineCameraMath.normalizeAngleDeg(overviewYawDeg + dx * 0.3f);
            overviewPitchDeg = SplineCameraMath.clamp(overviewPitchDeg - dy * 0.2f, -78.0, -18.0);
            currentPose = computeOverviewPose();
        } else if (cameraMode == CameraMode.SEAT_FIRST_PERSON) {
            double yaw = SplineCameraMath.normalizeAngleDeg(currentPose.getYawDeg() - dx * 0.25f);
            double pitch = SplineCameraMath.clamp(currentPose.getPitchDeg() + dy * 0.2f, -25.0, 40.0);
            currentPose = new CameraPose(currentPose.getX(), currentPose.getY(), currentPose.getZ(), yaw, pitch);
        }
    }

    public synchronized void onZoom(float scaleFactor) {
        if (cameraMode == CameraMode.OVERVIEW) {
            overviewDist = SplineCameraMath.clamp(overviewDist / scaleFactor, 95.0, 260.0);
            currentPose = computeOverviewPose();
        }
    }

    public synchronized Seat pickSeatAt(float screenX, float screenY) {
        float[] world = new float[4];
        float[] clip = new float[4];
        Seat best = null;
        float bestDistSq = 56f * 56f;

        for (Seat s : seats) {
            world[0] = (float) s.getPosX();
            world[1] = (float) s.getPosY();
            world[2] = (float) s.getPosZ();
            world[3] = 1.0f;
            Matrix.multiplyMV(clip, 0, mvpMatrix, 0, world, 0);
            if (clip[3] <= 0.2f) continue;

            float ndcX = clip[0] / clip[3];
            float ndcY = clip[1] / clip[3];
            float sx = (ndcX * 0.5f + 0.5f) * viewportWidth;
            float sy = (1.0f - (ndcY * 0.5f + 0.5f)) * viewportHeight;

            float dSq = (sx - screenX) * (sx - screenX) + (sy - screenY) * (sy - screenY);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = s;
            }
        }
        return best;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        int vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER);
        int fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, vs);
        GLES20.glAttachShader(program, fs);
        GLES20.glLinkProgram(program);

        posHandle = GLES20.glGetAttribLocation(program, "aPosition");
        colorHandle = GLES20.glGetAttribLocation(program, "aColor");
        mvpHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix");

        buildStaticSicsMesh();
        rebuildSeatMesh();
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        viewportWidth = Math.max(1, width);
        viewportHeight = Math.max(1, height);
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight);
        float aspect = (float) viewportWidth / (float) viewportHeight;
        Matrix.perspectiveM(projMatrix, 0, 48f, aspect, 0.5f, 600f);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        double dt = lastTimeNs == 0L ? 0.0 : (now - lastTimeNs) / 1_000_000_000.0;
        lastTimeNs = now;

        CameraPose poseSnapshot;
        boolean nightSnapshot;
        synchronized (this) {
            if (cameraMode == CameraMode.FLY_TO_ROW || cameraMode == CameraMode.FLY_TO_OVERVIEW) {
                flyElapsed += dt;
                double t = Math.min(1.0, flyElapsed / FLY_DURATION);
                currentPose = SplineCameraMath.interpolateFlyThrough(startPose, targetPose, t);
                if (t >= 1.0) {
                    cameraMode = cameraMode == CameraMode.FLY_TO_ROW ? CameraMode.SEAT_FIRST_PERSON : CameraMode.OVERVIEW;
                    notifyMode();
                }
            }
            poseSnapshot = currentPose;
            nightSnapshot = nightMode;
        }

        if (nightSnapshot) {
            GLES20.glClearColor(0.04f, 0.06f, 0.11f, 1.0f);
        } else {
            GLES20.glClearColor(0.62f, 0.79f, 0.91f, 1.0f);
        }
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);

        double yawRad = Math.toRadians(poseSnapshot.getYawDeg());
        double pitchRad = Math.toRadians(poseSnapshot.getPitchDeg());
        float fx = (float) (Math.cos(pitchRad) * Math.sin(yawRad));
        float fy = (float) Math.sin(pitchRad);
        float fz = (float) (-Math.cos(pitchRad) * Math.cos(yawRad));

        float cx = (float) poseSnapshot.getX();
        float cy = (float) poseSnapshot.getY();
        float cz = (float) poseSnapshot.getZ();

        Matrix.setLookAtM(viewMatrix, 0, cx, cy, cz, cx + fx, cy + fy, cz + fz, 0f, 1f, 0f);
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0);

        GLES20.glUseProgram(program);
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvpMatrix, 0);

        drawBuffer(staticBuffer, staticVertexCount);
        drawBuffer(seatBuffer, seatVertexCount);
    }

    private void drawBuffer(FloatBuffer buffer, int count) {
        if (buffer == null || count <= 0) return;
        buffer.position(0);
        GLES20.glEnableVertexAttribArray(posHandle);
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer);
        buffer.position(3);
        GLES20.glEnableVertexAttribArray(colorHandle);
        GLES20.glVertexAttribPointer(colorHandle, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count);
    }

    private CameraPose computeOverviewPose() {
        double pRad = Math.toRadians(-overviewPitchDeg);
        double yRad = Math.toRadians(overviewYawDeg);
        double h = overviewDist * Math.cos(pRad);
        return SplineCameraMath.lookAt(-h * Math.sin(yRad), overviewDist * Math.sin(pRad), h * Math.cos(yRad), 0, 0, 0);
    }

    private void notifyMode() {
        if (cameraListener != null) {
            cameraListener.onCameraModeChanged(cameraMode);
        }
    }

    private void buildStaticSicsMesh() {
        List<Float> v = new ArrayList<>(40_000);
        // Outer Lakatura terrain
        addBox(v, 0, -0.3f, 0, 320, 0.3f, 320, 0.16f, 0.35f, 0.14f);
        // Oval mowed outfield segments
        int segs = 48;
        for (int i = 0; i < segs; i++) {
            double a0 = 2.0 * Math.PI * i / segs;
            double a1 = 2.0 * Math.PI * (i + 1) / segs;
            float stripe = (i % 2 == 0) ? 0.30f : 0.35f;
            addTri(v, 0, 0.02f, 0,
                    (float) (64 * Math.cos(a0)), 0.02f, (float) (72 * Math.sin(a0)),
                    (float) (64 * Math.cos(a1)), 0.02f, (float) (72 * Math.sin(a1)),
                    stripe, 0.62f, 0.22f);
        }
        // Center pitch square (5 pitches)
        addBox(v, 0, 0.08f, 0, 16, 0.04f, 22, 0.48f, 0.67f, 0.29f);
        for (int i = -2; i <= 2; i++) {
            addBox(v, i * 3.1f, 0.12f, 0, 2.5f, 0.04f, 20.1f, 0.80f, 0.72f, 0.52f);
        }

        // North Grand Stand + 11 red gables
        addBox(v, 0, 7f, -93.5f, 96, 14, 12, 0.88f, 0.88f, 0.86f);
        addBox(v, 0, 3.2f, -75.5f, 22, 6.2f, 1, 0.12f, 0.14f, 0.16f);
        for (int i = -5; i <= 5; i++) {
            float h = (i == 0) ? 4.8f : 3.4f;
            addBox(v, i * 8.6f, 14f + h * 0.5f, -91.5f, 8.0f, h, 14f, 0.66f, 0.17f, 0.15f);
        }

        // South Media Center trapezoidal portal
        addBox(v, -22.5f, 8.2f, 82.5f, 2.4f, 16.5f, 15, 0.92f, 0.93f, 0.91f);
        addBox(v, 22.5f, 8.2f, 82.5f, 2.4f, 16.5f, 15, 0.92f, 0.93f, 0.91f);
        addBox(v, 0, 16.4f, 82f, 47.4f, 1.8f, 16.5f, 0.92f, 0.93f, 0.91f);
        addBox(v, 0, 2.6f, 76f, 20f, 5f, 1.2f, 0.11f, 0.12f, 0.13f);
        addBox(v, 0, 9.3f, 83f, 42f, 6.2f, 11f, 0.22f, 0.36f, 0.42f);

        // Eastern 2-tier RCC Gallery + white tensile canopy bays
        for (int i = 0; i < 16; i++) {
            double deg = -56.0 + (114.0) * ((i + 0.5) / 16.0);
            double rad = Math.toRadians(deg);
            addBox(v, (float) (72.5 * Math.cos(rad)), 2.1f, (float) (80.5 * Math.sin(rad)), 8.5f, 4.2f, 8.5f, 0.82f, 0.83f, 0.81f);
            addBox(v, (float) (81.5 * Math.cos(rad)), 9.8f, (float) (89.5 * Math.sin(rad)), 8.5f, 2.2f, 8.5f, 0.93f, 0.94f, 0.92f);
            addBox(v, (float) (81.0 * Math.cos(rad)), 15.8f, (float) (89.0 * Math.sin(rad)), 9.5f, 1.2f, 9.5f, 0.96f, 0.96f, 0.95f);
        }

        // NW Green Gallery hillock steps
        for (int r = 0; r < 7; r++) {
            double rt = r / 6.0;
            float rx = (float) (69.0 + rt * 22.0);
            float rz = (float) (76.0 + rt * 22.0);
            float y = (float) (1.2 + rt * 12.2);
            for (int c = 0; c < 8; c++) {
                double rad = Math.toRadians(-166.0 + c * 5.8);
                addBox(v, (float) (rx * Math.cos(rad)), y, (float) (rz * Math.sin(rad)), 8f, 1.8f, 8f, 0.28f, 0.58f, 0.23f);
            }
        }

        // SW Western Gallery + Giant LED Screen
        for (int i = 0; i < 8; i++) {
            double rad = Math.toRadians(120.0 + i * 7.0);
            addBox(v, (float) (72.5 * Math.cos(rad)), 2.3f, (float) (80.5 * Math.sin(rad)), 8.8f, 4.6f, 8.8f, 0.80f, 0.82f, 0.79f);
        }
        addBox(v, -77f, 11.6f, 13.5f, 1.2f, 7.2f, 18.0f, 0.14f, 0.16f, 0.19f);

        // 4 Floodlight Towers
        for (double[] t : SylhetStadiumBlueprint.FLOODLIGHT_TOWERS) {
            float x = (float) t[0], yb = (float) t[1], z = (float) t[2], h = (float) t[3];
            addBox(v, x, yb + h * 0.5f, z, 2.0f, h, 2.0f, 0.70f, 0.72f, 0.75f);
            addBox(v, x, yb + h + 1.8f, z, 8.5f, 5.5f, 2.5f, 0.95f, 0.96f, 0.98f);
        }

        staticVertexCount = v.size() / FLOATS_PER_VERTEX;
        staticBuffer = toFloatBuffer(v);
    }

    private void rebuildSeatMesh() {
        List<Float> v = new ArrayList<>(seats.size() * 36 * FLOATS_PER_VERTEX);
        for (Seat s : seats) {
            boolean isSel = selectedSeat != null && s.getId() == selectedSeat.getId();
            boolean isRow = selectedSeat != null
                    && s.getStandCode().equals(selectedSeat.getStandCode())
                    && s.getBlockLabel().equals(selectedSeat.getBlockLabel())
                    && s.getRowLabel().equals(selectedSeat.getRowLabel())
                    && s.getStatus() == SeatStatus.AVAILABLE;

            float r, g, b;
            float size = 0.9f;
            if (isSel) {
                r = 1.0f; g = 0.84f; b = 0.22f;
                size = 1.35f;
            } else if (isRow) {
                r = 0.96f; g = 0.66f; b = 0.15f;
                size = 1.1f;
            } else if (s.getStatus() == SeatStatus.BOOKED) {
                r = 0.36f; g = 0.38f; b = 0.40f;
            } else if (StandCategory.GREEN_GALLERY.name().equals(s.getStandCode())) {
                r = 0.36f; g = 0.72f; b = 0.28f;
            } else if (s.getSeatNumber() % 7 <= 1) {
                r = 0.74f; g = 0.18f; b = 0.18f;
            } else {
                r = 0.14f; g = 0.56f; b = 0.27f;
            }
            addBox(v, (float) s.getPosX(), (float) s.getPosY(), (float) s.getPosZ(), size, 0.75f, size, r, g, b);
        }
        seatVertexCount = v.size() / FLOATS_PER_VERTEX;
        seatBuffer = toFloatBuffer(v);
    }

    private static FloatBuffer toFloatBuffer(List<Float> list) {
        ByteBuffer bb = ByteBuffer.allocateDirect(list.size() * 4);
        bb.order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        for (int i = 0; i < list.size(); i++) {
            fb.put(list.get(i));
        }
        fb.position(0);
        return fb;
    }

    private static void addBox(List<Float> out, float cx, float cy, float cz,
                               float sx, float sy, float sz, float r, float g, float b) {
        float hx = sx * 0.5f, hy = sy * 0.5f, hz = sz * 0.5f;
        float x0 = cx - hx, x1 = cx + hx;
        float y0 = cy - hy, y1 = cy + hy;
        float z0 = cz - hz, z1 = cz + hz;
        // Top
        addQuad(out, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, b);
        // Front (+Z) & Back (-Z)
        addQuad(out, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r * 0.88f, g * 0.88f, b * 0.88f);
        addQuad(out, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r * 0.82f, g * 0.82f, b * 0.82f);
        // Left (-X) & Right (+X)
        addQuad(out, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r * 0.78f, g * 0.78f, b * 0.78f);
        addQuad(out, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r * 0.92f, g * 0.92f, b * 0.92f);
    }

    private static void addQuad(List<Float> out,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                float x2, float y2, float z2, float x3, float y3, float z3,
                                float r, float g, float b) {
        addTri(out, x0, y0, z0, x1, y1, z1, x2, y2, z2, r, g, b);
        addTri(out, x0, y0, z0, x2, y2, z2, x3, y3, z3, r, g, b);
    }

    private static void addTri(List<Float> out,
                               float x0, float y0, float z0,
                               float x1, float y1, float z1,
                               float x2, float y2, float z2,
                               float r, float g, float b) {
        out.add(x0); out.add(y0); out.add(z0); out.add(r); out.add(g); out.add(b);
        out.add(x1); out.add(y1); out.add(z1); out.add(r); out.add(g); out.add(b);
        out.add(x2); out.add(y2); out.add(z2); out.add(r); out.add(g); out.add(b);
    }

    private static int compileShader(int type, String src) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, src);
        GLES20.glCompileShader(shader);
        return shader;
    }
}
