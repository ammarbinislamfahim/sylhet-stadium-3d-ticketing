package com.sics.android.view;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandCategory;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.CameraPose;
import com.sics.core.stadium.CricketBallPhysics;
import com.sics.core.stadium.SplineCameraMath;
import com.sics.core.stadium.StandGeometrySpec;
import com.sics.core.stadium.SylhetStadiumBlueprint;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * OpenGL ES 2.0 3D renderer for Sylhet International Cricket Stadium (SICS) on Android
 * featuring exact stepped concrete/grass risers, sculpted seats, LED fascia strips,
 * and 2-stage video fly-through camera choreography.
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
    private static final double FLY_BLOCK_DURATION = 1.15;
    private static final double FLY_ROW_DURATION = 1.05;
    private static final double ROW_HOLD_DURATION = 0.40;
    private static final double TURN_PITCH_DURATION = 0.90;
    private static final double FLY_OVERVIEW_DURATION = 1.35;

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
    private final FloatBuffer ballBuffer = ByteBuffer.allocateDirect(8 * 30 * FLOATS_PER_VERTEX * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final List<Float> ballScratch = new ArrayList<>(8 * 30 * FLOATS_PER_VERTEX);

    private List<Seat> seats = new ArrayList<>();
    private Seat selectedSeat;
    private boolean nightMode = true;
    private volatile boolean ballSimActive = false;
    private double ballSimElapsed = 0.0;
    private int viewportWidth = 1;
    private int viewportHeight = 1;

    private CameraMode cameraMode = CameraMode.OVERVIEW;
    private CameraPose startPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private CameraPose blockPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private CameraPose rowPreviewPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private CameraPose seatedPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private CameraPose targetPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private CameraPose currentPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private Seat anchorSeat;
    private double flyElapsed = 0.0;
    private long lastTimeNs = 0L;
    private double overviewYawDeg = 0.0;
    private double overviewPitchDeg = -51.5;
    private double overviewDist = 188.0;

    private CameraStateListener cameraListener;

    public void setCameraStateListener(CameraStateListener listener) {
        this.cameraListener = listener;
    }

    public synchronized void setNightMode(boolean nightMode) {
        this.nightMode = nightMode;
    }

    public synchronized void setBallSimActive(boolean active) {
        this.ballSimActive = active;
        if (active) {
            this.ballSimElapsed = 0.0;
        }
    }

    public synchronized void updateSeats(List<Seat> newSeats, Seat selected) {
        this.seats = new ArrayList<>(newSeats);
        this.selectedSeat = selected;
        rebuildSeatMesh();
    }

    public synchronized CameraMode getCameraMode() {
        return cameraMode;
    }

    public synchronized void flyToBlock(Seat seat) {
        this.selectedSeat = seat;
        this.anchorSeat = seat;
        rebuildSeatMesh();
        if (seat != null) {
            this.startPose = currentPose;
            this.blockPose = SplineCameraMath.blockSelectPose(seat.getPosX(), seat.getPosY(), seat.getPosZ());
            this.targetPose = this.blockPose;
            this.flyElapsed = 0.0;
            this.cameraMode = CameraMode.FLY_TO_BLOCK;
            notifyMode();
        }
    }

    public synchronized void backToBlock() {
        if (anchorSeat == null) {
            flyToOverview();
            return;
        }
        this.startPose = currentPose;
        this.targetPose = this.blockPose;
        this.flyElapsed = 0.0;
        this.cameraMode = CameraMode.FLY_TO_BLOCK;
        notifyMode();
    }

    public synchronized void flyToSeat(Seat seat) {
        this.selectedSeat = seat;
        this.anchorSeat = seat;
        rebuildSeatMesh();
        if (seat != null) {
            this.startPose = currentPose;
            this.blockPose = SplineCameraMath.blockSelectPose(seat.getPosX(), seat.getPosY(), seat.getPosZ());
            this.rowPreviewPose = SplineCameraMath.rowPreviewPose(seat.getPosX(), seat.getPosY(), seat.getPosZ());
            this.seatedPose = SplineCameraMath.seatFirstPersonPose(seat.getPosX(), seat.getPosY(), seat.getPosZ());
            this.targetPose = this.rowPreviewPose;
            this.flyElapsed = 0.0;
            this.cameraMode = CameraMode.FLY_TO_ROW;
            notifyMode();
        }
    }

    public synchronized void selectSeatInBlock(Seat seat) {
        this.selectedSeat = seat;
        this.anchorSeat = seat;
        rebuildSeatMesh();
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
        } else if (cameraMode == CameraMode.BLOCK_SELECT) {
            double yaw = SplineCameraMath.normalizeAngleDeg(currentPose.getYawDeg() - dx * 0.22f);
            double pitch = SplineCameraMath.clamp(currentPose.getPitchDeg() + dy * 0.18f, -55.0, 15.0);
            currentPose = new CameraPose(currentPose.getX(), currentPose.getY(), currentPose.getZ(), yaw, pitch);
        } else if (cameraMode == CameraMode.SEAT_FIRST_PERSON) {
            double yaw = SplineCameraMath.normalizeAngleDeg(currentPose.getYawDeg() - dx * 0.25f);
            double pitch = SplineCameraMath.clamp(currentPose.getPitchDeg() + dy * 0.2f, -25.0, 40.0);
            currentPose = new CameraPose(currentPose.getX(), currentPose.getY(), currentPose.getZ(), yaw, pitch);
        }
    }

    public synchronized void onZoom(float scaleFactor) {
        if (cameraMode == CameraMode.OVERVIEW) {
            overviewDist = SplineCameraMath.clamp(overviewDist / scaleFactor, 85.0, 265.0);
            currentPose = computeOverviewPose();
        }
    }

    public synchronized Seat pickSeatAt(float screenX, float screenY) {
        float[] world = new float[4];
        float[] clip = new float[4];
        Seat best = null;
        float bestDistSq = 76f * 76f;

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
        Matrix.perspectiveM(projMatrix, 0, 48f, aspect, 0.4f, 650f);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        double dt = lastTimeNs == 0L ? 0.0 : (now - lastTimeNs) / 1_000_000_000.0;
        lastTimeNs = now;

        CameraPose poseSnapshot;
        boolean nightSnapshot;
        synchronized (this) {
            if (cameraMode == CameraMode.FLY_TO_BLOCK) {
                flyElapsed += dt;
                double t = Math.min(1.0, flyElapsed / FLY_BLOCK_DURATION);
                currentPose = SplineCameraMath.interpolateFlyThrough(startPose, targetPose, t);
                if (t >= 1.0) {
                    cameraMode = CameraMode.BLOCK_SELECT;
                    notifyMode();
                }
            } else if (cameraMode == CameraMode.FLY_TO_ROW) {
                flyElapsed += dt;
                if (flyElapsed < FLY_ROW_DURATION) {
                    currentPose = SplineCameraMath.interpolateFlyThrough(startPose, rowPreviewPose, flyElapsed / FLY_ROW_DURATION);
                } else if (flyElapsed < FLY_ROW_DURATION + ROW_HOLD_DURATION) {
                    currentPose = rowPreviewPose;
                } else {
                    startPose = rowPreviewPose;
                    targetPose = seatedPose;
                    flyElapsed = 0.0;
                    cameraMode = CameraMode.TURN_TO_PITCH;
                    notifyMode();
                }
            } else if (cameraMode == CameraMode.TURN_TO_PITCH) {
                flyElapsed += dt;
                double t = Math.min(1.0, flyElapsed / TURN_PITCH_DURATION);
                currentPose = SplineCameraMath.interpolateLinear(startPose, seatedPose, t);
                if (t >= 1.0) {
                    cameraMode = CameraMode.SEAT_FIRST_PERSON;
                    notifyMode();
                }
            } else if (cameraMode == CameraMode.FLY_TO_OVERVIEW) {
                flyElapsed += dt;
                double t = Math.min(1.0, flyElapsed / FLY_OVERVIEW_DURATION);
                currentPose = SplineCameraMath.interpolateFlyThrough(startPose, targetPose, t);
                if (t >= 1.0) {
                    cameraMode = CameraMode.OVERVIEW;
                    notifyMode();
                }
            }
            poseSnapshot = currentPose;
            nightSnapshot = nightMode;
        }

        if (nightSnapshot) {
            GLES20.glClearColor(0.043f, 0.051f, 0.071f, 1.0f);
        } else {
            GLES20.glClearColor(0.66f, 0.80f, 0.90f, 1.0f);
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

        if (ballSimActive) {
            ballSimElapsed += dt;
            double bx = selectedSeat != null ? selectedSeat.getPosX() : 22.0;
            double bz = selectedSeat != null ? selectedSeat.getPosZ() : 78.0;
            ballScratch.clear();
            for (int i = 0; i < 8; i++) {
                double[] p = CricketBallPhysics.sampleBallPosition(Math.max(0.0, ballSimElapsed - i * 0.06), bx, bz);
                float sz = (i == 0) ? 0.65f : Math.max(0.20f, 0.45f - i * 0.04f);
                float r = (i == 0) ? 0.90f : 0.22f;
                float gCol = (i == 0) ? 0.18f : 0.74f;
                float bCol = (i == 0) ? 0.18f : 0.98f;
                addBox(ballScratch, (float) p[0], (float) p[1], (float) p[2], sz, sz, sz, r, gCol, bCol);
            }
            ballBuffer.clear();
            for (int i = 0; i < ballScratch.size(); i++) {
                ballBuffer.put(ballScratch.get(i));
            }
            ballBuffer.position(0);
            drawBuffer(ballBuffer, ballScratch.size() / FLOATS_PER_VERTEX);
        }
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
        List<Float> v = new ArrayList<>(60_000);
        addBox(v, 0, -0.3f, 0, 340, 0.3f, 340, 0.09f, 0.17f, 0.09f);

        int segs = 48;
        for (int i = 0; i < segs; i++) {
            double a0 = 2.0 * Math.PI * i / segs;
            double a1 = 2.0 * Math.PI * (i + 1) / segs;
            float r = (i % 2 == 0) ? 0.13f : 0.16f;
            float g = (i % 2 == 0) ? 0.34f : 0.38f;
            float b = (i % 2 == 0) ? 0.17f : 0.19f;
            addTri(v, 0, 0.02f, 0,
                    (float) (64 * Math.cos(a0)), 0.02f, (float) (72 * Math.sin(a0)),
                    (float) (64 * Math.cos(a1)), 0.02f, (float) (72 * Math.sin(a1)),
                    r, g, b);
        }

        // Center pitch square (5 pitches)
        addBox(v, 0, 0.08f, 0, 16.5f, 0.04f, 22.8f, 0.18f, 0.39f, 0.21f);
        for (int i = -2; i <= 2; i++) {
            addBox(v, i * 3.15f, 0.12f, 0, 2.5f, 0.04f, 20.1f, 0.60f, 0.53f, 0.40f);
        }

        // True stepped concrete/grass risers directly from StandGeometrySpec
        for (StandGeometrySpec spec : SylhetStadiumBlueprint.getStandSpecs()) {
            boolean isGreen = spec.getCategory() == StandCategory.GREEN_GALLERY;
            float cr = isGreen ? 0.14f : 0.16f;
            float cg = isGreen ? 0.31f : 0.17f;
            float cb = isGreen ? 0.16f : 0.20f;

            double depthStep = spec.isLinearNorthWing()
                    ? Math.abs(spec.getROuterZ() - spec.getRInnerZ()) / Math.max(1, spec.getRows() - 1)
                    : Math.abs(spec.getROuterX() - spec.getRInnerX()) / Math.max(1, spec.getRows() - 1);
            double halfTread = Math.max(0.65, depthStep * 0.56);
            int arcSegs = spec.isLinearNorthWing() ? 8 : 20;

            for (int r = 0; r < spec.getRows(); r++) {
                float yTop = (float) spec.treadY(r);
                float yBot = (float) Math.max(0.0, yTop - Math.max(0.95, spec.getStepRise() * 1.15));
                for (int s = 0; s < arcSegs; s++) {
                    double t0 = (double) s / arcSegs;
                    double t1 = (double) (s + 1) / arcSegs;
                    float x0f, z0f, x1f, z1f, x0b, z0b, x1b, z1b;
                    if (spec.isLinearNorthWing()) {
                        double xA = spec.getXStart() - 1.0 + (spec.getXEnd() - spec.getXStart() + 2.0) * t0;
                        double xB = spec.getXStart() - 1.0 + (spec.getXEnd() - spec.getXStart() + 2.0) * t1;
                        double zC = spec.radialZ(r);
                        x0f = (float) xA; z0f = (float) (zC + halfTread);
                        x1f = (float) xB; z1f = (float) (zC + halfTread);
                        x0b = (float) xA; z0b = (float) (zC - halfTread);
                        x1b = (float) xB; z1b = (float) (zC - halfTread);
                    } else {
                        double rad0 = Math.toRadians(spec.getDegStart() + (spec.getDegEnd() - spec.getDegStart()) * t0);
                        double rad1 = Math.toRadians(spec.getDegStart() + (spec.getDegEnd() - spec.getDegStart()) * t1);
                        double rxF = spec.radialX(r) - halfTread;
                        double rzF = spec.radialZ(r) - halfTread;
                        double rxB = spec.radialX(r) + halfTread;
                        double rzB = spec.radialZ(r) + halfTread;
                        x0f = (float) (rxF * Math.cos(rad0)); z0f = (float) (rzF * Math.sin(rad0));
                        x1f = (float) (rxF * Math.cos(rad1)); z1f = (float) (rzF * Math.sin(rad1));
                        x0b = (float) (rxB * Math.cos(rad0)); z0b = (float) (rzB * Math.sin(rad0));
                        x1b = (float) (rxB * Math.cos(rad1)); z1b = (float) (rzB * Math.sin(rad1));
                    }
                    addQuad(v, x0f, yTop, z0f, x1f, yTop, z1f, x1b, yTop, z1b, x0b, yTop, z0b, cr, cg, cb);
                    addQuad(v, x0f, yBot, z0f, x1f, yBot, z1f, x1f, yTop, z1f, x0f, yTop, z0f, cr * 0.78f, cg * 0.78f, cb * 0.78f);
                }
            }
        }

        // North Grand Stand rear spine + 18m sightscreen + raised 11-vault terracotta canopy
        addBox(v, 0, 8.2f, -95.2f, 96, 16.4f, 6, 0.88f, 0.89f, 0.91f);
        addBox(v, 0, 3.0f, -75.2f, 18, 5.8f, 1.0f, 0.08f, 0.10f, 0.12f);
        for (int i = -5; i <= 5; i++) {
            float h = (i == 0) ? 4.4f : 2.8f;
            addBox(v, i * 8.6f, 17.2f + h * 0.5f, -93.6f, 8.2f, h, 14f, 0.58f, 0.20f, 0.16f);
        }

        // South Media Center pavilion (tinted architectural glazing + 18m sightscreen)
        addBox(v, -22.0f, 8.5f, 82.5f, 2.0f, 17.0f, 14, 0.88f, 0.89f, 0.91f);
        addBox(v, 22.0f, 8.5f, 82.5f, 2.0f, 17.0f, 14, 0.88f, 0.89f, 0.91f);
        addBox(v, 0, 17.0f, 82.5f, 48.0f, 1.5f, 15.5f, 0.88f, 0.89f, 0.91f);
        addBox(v, 0, 2.6f, 76f, 18f, 5.0f, 1.0f, 0.08f, 0.09f, 0.11f);
        addBox(v, 0, 10.6f, 83f, 42f, 8.2f, 10f, 0.10f, 0.18f, 0.27f);

        // Eastern tensile canopy bays (raised to y=19.3..21.3m for back-row clearance)
        for (int i = 0; i < 16; i++) {
            double deg = -56.0 + 114.0 * ((i + 0.5) / 16.0);
            double rad = Math.toRadians(deg);
            addBox(v, (float) (85.0 * Math.cos(rad)), 19.6f, (float) (93.0 * Math.sin(rad)), 9.5f, 1.6f, 9.5f, 0.94f, 0.95f, 0.97f);
            addBox(v, (float) (76.6 * Math.cos(rad)), 8.95f, (float) (84.6 * Math.sin(rad)), 8.2f, 0.95f, 0.6f, 0.82f, 0.62f, 0.16f);
        }

        // Giant LED Screen smoothly behind Western Gallery
        addBox(v, -86.5f, 12.6f, 17.5f, 1.2f, 8.0f, 20.0f, 0.12f, 0.24f, 0.34f);

        // 4 Floodlight Towers
        for (double[] t : SylhetStadiumBlueprint.FLOODLIGHT_TOWERS) {
            float x = (float) t[0], yb = (float) t[1], z = (float) t[2], h = (float) t[3];
            addBox(v, x, yb + h * 0.5f, z, 2.2f, h, 2.2f, 0.64f, 0.68f, 0.72f);
            addBox(v, x, yb + h + 1.6f, z, 9.6f, 6.0f, 1.8f, 0.98f, 0.96f, 0.88f);
        }

        // Exterior ContextBD Master-Plan: Loop Road, North Courtyard, NE Retention Lake, and SW Outer Practice Ground (Ground 2)
        for (int i = 0; i < segs; i++) {
            double a0 = 2.0 * Math.PI * i / segs;
            double a1 = 2.0 * Math.PI * (i + 1) / segs;
            float rxIn = 107f, rzIn = 113f, rxOut = 118f, rzOut = 124f;
            addQuad(v,
                    (float) (rxIn * Math.cos(a0)), 0.04f, (float) (rzIn * Math.sin(a0)),
                    (float) (rxOut * Math.cos(a0)), 0.04f, (float) (rzOut * Math.sin(a0)),
                    (float) (rxOut * Math.cos(a1)), 0.04f, (float) (rzOut * Math.sin(a1)),
                    (float) (rxIn * Math.cos(a1)), 0.04f, (float) (rzIn * Math.sin(a1)),
                    0.11f, 0.13f, 0.17f);
        }
        addBox(v, 0, 0.05f, -110f, 90f, 0.05f, 24f, 0.18f, 0.21f, 0.26f); // North Main Gate Plaza
        addBox(v, 162f, 0.04f, -78f, 68f, 0.04f, 42f, 0.08f, 0.20f, 0.31f); // NE Lakatura Retention Lake
        addBox(v, -92f, 0.04f, 178f, 82f, 0.05f, 60f, 0.13f, 0.32f, 0.16f); // SW Outer Practice Ground (Ground 2)

        staticVertexCount = v.size() / FLOATS_PER_VERTEX;
        staticBuffer = toFloatBuffer(v);
    }

    private void rebuildSeatMesh() {
        List<Float> v = new ArrayList<>(seats.size() * 72 * FLOATS_PER_VERTEX);
        for (Seat s : seats) {
            boolean isSel = selectedSeat != null && s.getId() == selectedSeat.getId();
            boolean isRow = selectedSeat != null
                    && s.getStandCode().equals(selectedSeat.getStandCode())
                    && s.getBlockLabel().equals(selectedSeat.getBlockLabel())
                    && s.getRowLabel().equals(selectedSeat.getRowLabel())
                    && s.getStatus() == SeatStatus.AVAILABLE;

            float r, g, b;
            float scale = 1.0f;
            if (isSel) {
                r = 1.0f; g = 0.84f; b = 0.24f;
                scale = 1.24f;
            } else if (isRow) {
                r = 0.96f; g = 0.68f; b = 0.18f;
                scale = 1.08f;
            } else if (s.getStatus() == SeatStatus.BOOKED) {
                r = 0.11f; g = 0.12f; b = 0.15f;
            } else if (StandCategory.GREEN_GALLERY.name().equals(s.getStandCode())) {
                r = 0.18f; g = 0.40f; b = 0.21f;
            } else if (s.getStandCode().startsWith("GRAND_STAND")) {
                r = 0.45f; g = 0.33f; b = 0.23f;
            } else if (s.getSeatNumber() % 7 <= 1) {
                r = 0.46f; g = 0.15f; b = 0.16f;
            } else {
                r = 0.13f; g = 0.34f; b = 0.22f;
            }

            float sx = (float) s.getPosX();
            float sy = (float) s.getPosY();
            float sz = (float) s.getPosZ();
            float dist = Math.max(1f, (float) Math.hypot(sx, sz));
            float fx = -sx / dist;
            float fz = -sz / dist;

            // Sculpted cushion + backrest behind seat facing inward
            addBox(v, sx, sy - 0.02f, sz, 0.56f * scale, 0.14f * scale, 0.52f * scale, r, g, b);
            if (!StandCategory.GREEN_GALLERY.name().equals(s.getStandCode())) {
                addBox(v, sx - fx * 0.22f * scale, sy + 0.28f * scale, sz - fz * 0.22f * scale,
                        0.50f * scale, 0.50f * scale, 0.18f * scale, r * 0.92f, g * 0.92f, b * 0.92f);
            }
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
        addQuad(out, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, b);
        addQuad(out, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r * 0.88f, g * 0.88f, b * 0.88f);
        addQuad(out, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r * 0.82f, g * 0.82f, b * 0.82f);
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
