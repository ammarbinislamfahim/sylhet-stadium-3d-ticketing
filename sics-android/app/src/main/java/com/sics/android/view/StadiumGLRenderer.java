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
 * High-efficiency OpenGL ES 2.0 3D renderer for Sylhet International Cricket Stadium (SICS) on Android:
 * - Smooth per-vertex directional & twilight rim shading (no flat Minecraft blocks)
 * - Curved ergonomic bucket chairs, scalloped barrel roof, catenary tensile sails, elliptical Media Center
 * - Full ContextBD master plan: perimeter boulevard, approach highways, arrival plazas, parking bays,
 *   NE Lakatura lake, SW Outer Practice Ground (Ground 2), rolling tea hills, and anime sky dome.
 */
public final class StadiumGLRenderer implements GLSurfaceView.Renderer {

    private static final String VERTEX_SHADER =
            "uniform mat4 uMVPMatrix;\n" +
            "uniform float uLit;\n" +
            "uniform vec3 uKeyDir;\n" +
            "uniform vec3 uAmbient;\n" +
            "uniform vec3 uKeyColor;\n" +
            "attribute vec3 aPosition;\n" +
            "attribute vec3 aNormal;\n" +
            "attribute vec3 aColor;\n" +
            "varying vec3 vColor;\n" +
            "void main() {\n" +
            "  vec3 n = normalize(aNormal);\n" +
            "  float diff = max(abs(dot(n, uKeyDir)) * 0.85, 0.0);\n" +
            "  float hemi = 0.5 + 0.5 * clamp(n.y, -1.0, 1.0);\n" +
            "  vec3 lit = aColor * (uAmbient * (0.72 + 0.38 * hemi) + uKeyColor * diff);\n" +
            "  vColor = mix(aColor, clamp(lit, 0.0, 1.0), uLit);\n" +
            "  gl_Position = uMVPMatrix * vec4(aPosition, 1.0);\n" +
            "}\n";

    private static final String FRAGMENT_SHADER =
            "precision mediump float;\n" +
            "varying vec3 vColor;\n" +
            "void main() {\n" +
            "  gl_FragColor = vec4(vColor, 1.0);\n" +
            "}\n";

    private static final int FLOATS_PER_VERTEX = 9; // x, y, z, nx, ny, nz, r, g, b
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
    private int normHandle;
    private int colorHandle;
    private int mvpHandle;
    private int litHandle;
    private int keyDirHandle;
    private int ambientHandle;
    private int keyColorHandle;

    private FloatBuffer nightSkyBuffer;
    private int nightSkyCount;
    private FloatBuffer daySkyBuffer;
    private int daySkyCount;

    private FloatBuffer staticBuffer;
    private int staticVertexCount;
    private volatile FloatBuffer seatBuffer;
    private volatile int seatVertexCount;

    private final FloatBuffer ballBuffer = ByteBuffer.allocateDirect(8 * 48 * FLOATS_PER_VERTEX * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final List<Float> ballScratch = new ArrayList<>(8 * 48 * FLOATS_PER_VERTEX);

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
            overviewDist = SplineCameraMath.clamp(overviewDist / scaleFactor, 85.0, 275.0);
            currentPose = computeOverviewPose();
        }
    }

    public synchronized Seat pickSeatAt(float screenX, float screenY) {
        float[] world = new float[4];
        float[] clip = new float[4];
        Seat best = null;
        float bestDistSq = 82f * 82f;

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
        normHandle = GLES20.glGetAttribLocation(program, "aNormal");
        colorHandle = GLES20.glGetAttribLocation(program, "aColor");
        mvpHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix");
        litHandle = GLES20.glGetUniformLocation(program, "uLit");
        keyDirHandle = GLES20.glGetUniformLocation(program, "uKeyDir");
        ambientHandle = GLES20.glGetUniformLocation(program, "uAmbient");
        keyColorHandle = GLES20.glGetUniformLocation(program, "uKeyColor");

        buildSkyDomes();
        buildStaticSicsMesh();
        rebuildSeatMesh();
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        viewportWidth = Math.max(1, width);
        viewportHeight = Math.max(1, height);
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight);
        float aspect = (float) viewportWidth / (float) viewportHeight;
        Matrix.perspectiveM(projMatrix, 0, 48f, aspect, 0.4f, 880f);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        double dt = lastTimeNs == 0L ? 0.0 : Math.min(0.1, (now - lastTimeNs) / 1_000_000_000.0);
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
            GLES20.glClearColor(0.024f, 0.035f, 0.075f, 1.0f);
        } else {
            GLES20.glClearColor(0.24f, 0.54f, 0.86f, 1.0f);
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

        if (nightSnapshot) {
            GLES20.glUniform3f(keyDirHandle, -0.45f, 0.80f, -0.35f);
            GLES20.glUniform3f(ambientHandle, 0.42f, 0.46f, 0.56f);
            GLES20.glUniform3f(keyColorHandle, 0.72f, 0.66f, 0.58f);
        } else {
            GLES20.glUniform3f(keyDirHandle, -0.42f, 0.86f, -0.28f);
            GLES20.glUniform3f(ambientHandle, 0.52f, 0.55f, 0.60f);
            GLES20.glUniform3f(keyColorHandle, 0.68f, 0.66f, 0.60f);
        }

        // 1) Unlit anime atmospheric sky dome
        GLES20.glUniform1f(litHandle, 0.0f);
        if (nightSnapshot) {
            drawBuffer(nightSkyBuffer, nightSkyCount);
        } else {
            drawBuffer(daySkyBuffer, daySkyCount);
        }

        // 2) Lit smooth-shaded stadium, exterior ContextBD streets/lake/practice ground, and batched seats
        GLES20.glUniform1f(litHandle, 1.0f);
        drawBuffer(staticBuffer, staticVertexCount);
        drawBuffer(seatBuffer, seatVertexCount);

        // 3) Emissive glowing 3D crimson cricket ball & cyan six-hit trajectory
        if (ballSimActive) {
            ballSimElapsed += dt;
            double bx = selectedSeat != null ? selectedSeat.getPosX() : 22.0;
            double bz = selectedSeat != null ? selectedSeat.getPosZ() : 78.0;
            ballScratch.clear();
            for (int i = 0; i < 8; i++) {
                double[] p = CricketBallPhysics.sampleBallPosition(Math.max(0.0, ballSimElapsed - i * 0.06), bx, bz);
                float sz = (i == 0) ? 0.36f : Math.max(0.11f, 0.24f - i * 0.02f);
                float r = (i == 0) ? 0.94f : 0.22f;
                float gCol = (i == 0) ? 0.20f : 0.78f;
                float bCol = (i == 0) ? 0.20f : 0.99f;
                addOctaSphere(ballScratch, (float) p[0], (float) p[1], (float) p[2], sz, r, gCol, bCol);
            }
            ballBuffer.clear();
            for (int i = 0; i < ballScratch.size(); i++) {
                ballBuffer.put(ballScratch.get(i));
            }
            ballBuffer.position(0);
            GLES20.glUniform1f(litHandle, 0.0f);
            drawBuffer(ballBuffer, ballScratch.size() / FLOATS_PER_VERTEX);
        }
    }

    private void drawBuffer(FloatBuffer buffer, int count) {
        if (buffer == null || count <= 0) return;
        buffer.position(0);
        GLES20.glEnableVertexAttribArray(posHandle);
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer);
        buffer.position(3);
        GLES20.glEnableVertexAttribArray(normHandle);
        GLES20.glVertexAttribPointer(normHandle, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer);
        buffer.position(6);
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

    private void buildSkyDomes() {
        nightSkyBuffer = buildSkyDomeBuffer(true);
        nightSkyCount = nightSkyBuffer.capacity() / FLOATS_PER_VERTEX;
        daySkyBuffer = buildSkyDomeBuffer(false);
        daySkyCount = daySkyBuffer.capacity() / FLOATS_PER_VERTEX;
    }

    private static FloatBuffer buildSkyDomeBuffer(boolean night) {
        List<Float> v = new ArrayList<>(12_000);
        int uSteps = 24;
        int vSteps = 10;
        float R = 390f;
        for (int iv = 0; iv < vSteps; iv++) {
            float vt0 = (float) iv / vSteps;
            float vt1 = (float) (iv + 1) / vSteps;
            double phi0 = Math.PI * 0.56 * vt0;
            double phi1 = Math.PI * 0.56 * vt1;

            float[] c0 = skyColorAt(vt0, night);
            float[] c1 = skyColorAt(vt1, night);
            float y0 = (float) (R * Math.cos(phi0)) - 20f;
            float y1 = (float) (R * Math.cos(phi1)) - 20f;
            float r0 = (float) (R * Math.sin(phi0));
            float r1 = (float) (R * Math.sin(phi1));

            for (int iu = 0; iu < uSteps; iu++) {
                double a0 = 2.0 * Math.PI * iu / uSteps;
                double a1 = 2.0 * Math.PI * (iu + 1) / uSteps;
                float x00 = (float) (r0 * Math.cos(a0)), z00 = (float) (r0 * Math.sin(a0));
                float x10 = (float) (r0 * Math.cos(a1)), z10 = (float) (r0 * Math.sin(a1));
                float x01 = (float) (r1 * Math.cos(a0)), z01 = (float) (r1 * Math.sin(a0));
                float x11 = (float) (r1 * Math.cos(a1)), z11 = (float) (r1 * Math.sin(a1));

                addVert(v, x00, y0, z00, 0, -1, 0, c0[0], c0[1], c0[2]);
                addVert(v, x10, y0, z10, 0, -1, 0, c0[0], c0[1], c0[2]);
                addVert(v, x01, y1, z01, 0, -1, 0, c1[0], c1[1], c1[2]);

                addVert(v, x10, y0, z10, 0, -1, 0, c0[0], c0[1], c0[2]);
                addVert(v, x11, y1, z11, 0, -1, 0, c1[0], c1[1], c1[2]);
                addVert(v, x01, y1, z01, 0, -1, 0, c1[0], c1[1], c1[2]);
            }
        }
        return toFloatBuffer(v);
    }

    private static float[] skyColorAt(float t, boolean night) {
        if (night) {
            if (t < 0.55f) {
                float u = t / 0.55f;
                return new float[]{0.02f + 0.08f * u, 0.03f + 0.09f * u, 0.08f + 0.16f * u};
            }
            float u = (t - 0.55f) / 0.45f;
            return new float[]{0.10f + 0.36f * u, 0.12f + 0.16f * u, 0.24f + 0.04f * u};
        } else {
            return new float[]{0.12f + 0.32f * t, 0.34f + 0.34f * t, 0.72f + 0.20f * t};
        }
    }

    private void buildStaticSicsMesh() {
        List<Float> v = new ArrayList<>(120_000);

        // 1) Rolling Lakatura Tea-Estate Hills surrounding the graded stadium plateau (30x30 grid)
        int grid = 30;
        float span = 350f;
        float[] gx = new float[grid * grid];
        float[] gy = new float[grid * grid];
        float[] gz = new float[grid * grid];
        for (int rz = 0; rz < grid; rz++) {
            float tz = (float) rz / (grid - 1);
            float z = -span + tz * 2f * span;
            for (int rx = 0; rx < grid; rx++) {
                float tx = (float) rx / (grid - 1);
                float x = -span + tx * 2f * span;
                double ell = Math.hypot(x / 118.0, z / 124.0);
                boolean graded = ell <= 1.05
                        || (x >= -170 && x <= 115 && z >= 100 && z <= 245)
                        || (x >= -55 && x <= 55 && z <= -100)
                        || (x >= 100 && z >= -110 && z <= 125);
                float y = -0.15f;
                if (!graded) {
                    double blend = Math.min(1.0, (ell - 1.05) * 2.4);
                    double hill = 7.2 * Math.sin(x * 0.021) * Math.cos(z * 0.019)
                            + 6.0 * Math.cos((x - z) * 0.016) + 3.5;
                    double westBias = x < -65 ? Math.min(15.0, (-x - 65) * 0.16) : 0.0;
                    double edgeFade = Math.max(0.0, 1.0 - Math.hypot(x, z) / span);
                    y = (float) (-0.15 + blend * Math.max(0.0, hill + westBias) * edgeFade);
                }
                int idx = rz * grid + rx;
                gx[idx] = x; gy[idx] = y; gz[idx] = z;
            }
        }
        for (int rz = 0; rz < grid - 1; rz++) {
            for (int rx = 0; rx < grid - 1; rx++) {
                int p0 = rz * grid + rx;
                int p1 = p0 + 1;
                int p2 = p0 + grid;
                int p3 = p2 + 1;
                float hillTint = (gy[p0] > 1.2f) ? 0.12f : 0.09f;
                addQuadUp(v, gx[p0], gy[p0], gz[p0], gx[p2], gy[p2], gz[p2],
                        gx[p3], gy[p3], gz[p3], gx[p1], gy[p1], gz[p1],
                        hillTint, 0.21f + (gy[p0] * 0.008f), 0.12f);
            }
        }

        // 2) Full ContextBD SICS Exterior Master Plan: Loop Boulevard, Approach Roads, Plazas, Lake & Ground 2
        int segs = 48;
        for (int i = 0; i < segs; i++) {
            double a0 = 2.0 * Math.PI * i / segs;
            double a1 = 2.0 * Math.PI * (i + 1) / segs;
            addRoadQuad(v,
                    (float) (107 * Math.cos(a0)), (float) (113 * Math.sin(a0)),
                    (float) (118 * Math.cos(a0)), (float) (124 * Math.sin(a0)),
                    (float) (118 * Math.cos(a1)), (float) (124 * Math.sin(a1)),
                    (float) (107 * Math.cos(a1)), (float) (113 * Math.sin(a1)),
                    i % 2 == 0);
        }
        // North Main Gate Approach Highway, East Airport Spur & South Service Road
        addHighwaySegment(v, 0f, -118f, -20f, -330f, 11f);
        addHighwaySegment(v, 112f, -8f, 320f, 92f, 10.5f);
        addHighwaySegment(v, 0f, 118f, -36f, 320f, 10f);
        addHighwaySegment(v, -82f, 76f, -138f, 138f, 8.5f);

        // North Main Gate-01 Arrival Plaza & NW/SE Parking Courts with painted lane marks
        addFlatDisc(v, 0f, 0.03f, -110f, 46f, 13f, 20, 0.21f, 0.24f, 0.29f);
        addFlatDisc(v, 100f, 0.03f, 0f, 16f, 44f, 20, 0.21f, 0.24f, 0.29f);
        addParkingCourt(v, -72f, -124f, 34f, 20f, 6);
        addParkingCourt(v, 82f, 128f, 48f, 28f, 7);

        // Main Gate-01 Arched Welcome Canopy + Eastern Gate Canopy
        addTaperedCylinder(v, -8.5f, 0f, -120f, 0.45f, 0.38f, 6.2f, 8, 0.44f, 0.48f, 0.54f);
        addTaperedCylinder(v, 8.5f, 0f, -120f, 0.45f, 0.38f, 6.2f, 8, 0.44f, 0.48f, 0.54f);
        addEllipticalDome(v, 0f, 5.8f, -120f, 13.5f, 4.5f, 1.8f, 14, 0.90f, 0.91f, 0.94f);
        addCatenarySail(v, 104f, 4.8f, -6f, 0.0, 5.5f, 5.5f, 2.8f, 0.90f, 0.91f, 0.94f);

        // NE Lakatura Retention Lake + Curved Stone Shoreline
        addFlatDisc(v, 162f, 0.02f, -78f, 42f, 26f, 24, 0.18f, 0.24f, 0.22f);
        addFlatDisc(v, 162f, 0.04f, -78f, 38f, 23f, 24, 0.08f, 0.22f, 0.35f);

        // SW Outer Practice Ground (Ground 2) + 3 clay practice strips + Curved SW Indoor Practice Pavilion
        addFlatDisc(v, -92f, 0.02f, 178f, 46f, 34f, 24, 0.13f, 0.34f, 0.17f);
        addFlatDisc(v, -92f, 0.03f, 178f, 44f, 32f, 24, 0.16f, 0.38f, 0.19f);
        for (int p = -1; p <= 1; p++) {
            addQuadUp(v, -92f + p * 2.6f - 0.9f, 0.05f, 169f, -92f + p * 2.6f - 0.9f, 0.05f, 187f,
                    -92f + p * 2.6f + 0.9f, 0.05f, 187f, -92f + p * 2.6f + 0.9f, 0.05f, 169f,
                    0.58f, 0.52f, 0.40f);
        }
        addEllipticalDome(v, -146f, 4.5f, 134f, 15.5f, 7.2f, 2.4f, 14, 0.90f, 0.91f, 0.94f);
        addRoundedPavilionLoop(v, -146f, 0f, 134f, 13.5f, 5.4f, 4.5f, 14, 0.14f, 0.17f, 0.22f);

        // 3) Main Stadium Mowed Striped Outfield + Pitch Square + Boundary Ring
        for (int i = 0; i < segs; i++) {
            double a0 = 2.0 * Math.PI * i / segs;
            double a1 = 2.0 * Math.PI * (i + 1) / segs;
            float stripe = (i % 2 == 0) ? 0.12f : 0.16f;
            addTri(v, 0, 0.02f, 0,
                    (float) (64 * Math.cos(a0)), 0.02f, (float) (72 * Math.sin(a0)),
                    (float) (64 * Math.cos(a1)), 0.02f, (float) (72 * Math.sin(a1)),
                    0, 1, 0, stripe, 0.34f, 0.17f);
        }
        addQuadUp(v, -8.2f, 0.05f, -11.4f, -8.2f, 0.05f, 11.4f, 8.2f, 0.05f, 11.4f, 8.2f, 0.05f, -11.4f,
                0.18f, 0.40f, 0.21f);
        for (int i = -2; i <= 2; i++) {
            float x0 = i * 3.15f - 1.25f, x1 = i * 3.15f + 1.25f;
            addQuadUp(v, x0, 0.07f, -10.06f, x0, 0.07f, 10.06f, x1, 0.07f, 10.06f, x1, 0.07f, -10.06f,
                    0.64f, 0.56f, 0.42f);
        }

        // 4) True Stepped Concrete/Grass Risers directly from StandGeometrySpec
        for (StandGeometrySpec spec : SylhetStadiumBlueprint.getStandSpecs()) {
            boolean isGreen = spec.getCategory() == StandCategory.GREEN_GALLERY;
            float cr = isGreen ? 0.15f : (spec.getYBase() > 6.0 ? 0.22f : 0.17f);
            float cg = isGreen ? 0.36f : (spec.getYBase() > 6.0 ? 0.24f : 0.19f);
            float cb = isGreen ? 0.18f : (spec.getYBase() > 6.0 ? 0.29f : 0.23f);

            double depthStep = spec.isLinearNorthWing()
                    ? Math.abs(spec.getROuterZ() - spec.getRInnerZ()) / Math.max(1, spec.getRows() - 1)
                    : Math.abs(spec.getROuterX() - spec.getRInnerX()) / Math.max(1, spec.getRows() - 1);
            double halfTread = Math.max(0.60, depthStep * 0.51);
            int arcSegs = spec.isLinearNorthWing() ? 10 : 24;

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
                        double rxF = spec.radialX(r) - halfTread, rzF = spec.radialZ(r) - halfTread;
                        double rxB = spec.radialX(r) + halfTread, rzB = spec.radialZ(r) + halfTread;
                        x0f = (float) (rxF * Math.cos(rad0)); z0f = (float) (rzF * Math.sin(rad0));
                        x1f = (float) (rxF * Math.cos(rad1)); z1f = (float) (rzF * Math.sin(rad1));
                        x0b = (float) (rxB * Math.cos(rad0)); z0b = (float) (rzB * Math.sin(rad0));
                        x1b = (float) (rxB * Math.cos(rad1)); z1b = (float) (rzB * Math.sin(rad1));
                    }
                    addQuadUp(v, x0f, yTop, z0f, x1f, yTop, z1f, x1b, yTop, z1b, x0b, yTop, z0b, cr, cg, cb);
                    addQuadNorm(v, x0f, yBot, z0f, x1f, yBot, z1f, x1f, yTop, z1f, x0f, yTop, z0f, cr * 0.78f, cg * 0.78f, cb * 0.78f);
                }
            }
        }

        // 5) North Grand Stand — Bowed Concrete Shell + Corner Cylinders + Illuminated VIP Glass + Smooth 11-Vault Roof
        addCurvedWall(v, -48f, 48f, -94.2f, -96.2f, 0f, 17.2f, 20, 0.87f, 0.88f, 0.90f);
        addTaperedCylinder(v, -48f, 0f, -94.8f, 4.0f, 4.0f, 17.4f, 12, 0.87f, 0.88f, 0.90f);
        addTaperedCylinder(v, 48f, 0f, -94.8f, 4.0f, 4.0f, 17.4f, 12, 0.87f, 0.88f, 0.90f);
        addCurvedWall(v, -44f, 44f, -92.4f, -93.6f, 11.8f, 16.6f, 18, 0.22f, 0.34f, 0.48f);
        addCurvedWall(v, -7f, 7f, -75.2f, -75.2f, 0.1f, 4.7f, 4, 0.08f, 0.10f, 0.13f);
        addScallopedGrandStandRoof(v, -48.5f, 48.5f, -86.2f, -101.0f, 17.2f);

        // 6) South Media Center — Rounded Cohesive 3-Tier Elliptical Glass Pavilion + Wing Roof
        addRoundedPavilionLoop(v, 0f, 0f, 84.5f, 22.0f, 6.2f, 6.4f, 24, 0.87f, 0.88f, 0.90f);
        addRoundedPavilionLoop(v, 0f, 6.4f, 84.5f, 21.2f, 5.6f, 9.2f, 24, 0.15f, 0.25f, 0.38f);
        addEllipticalDome(v, 0f, 16.2f, 84.5f, 25.0f, 8.2f, 2.0f, 20, 0.13f, 0.16f, 0.21f);
        addCurvedWall(v, -7f, 7f, 76.0f, 76.0f, 0.1f, 4.7f, 4, 0.08f, 0.10f, 0.13f);

        // 7) Eastern Gallery & Club House — Seamless Exterior Shell, Clean Rear Piers & 16 Catenary Sails
        addCurvedArcWall(v, -60, 62, 92.5f, 100.5f, 0f, 10.6f, 28, 0.15f, 0.17f, 0.22f);
        for (int i = 0; i < 16; i++) {
            double deg = -56.0 + 114.0 * ((i + 0.5) / 16.0);
            double rad = Math.toRadians(deg);
            addTaperedCylinder(v, (float) (88.2 * Math.cos(rad)), 0f, (float) (96.2 * Math.sin(rad)),
                    0.42f, 0.36f, 23.6f, 8, 0.38f, 0.42f, 0.48f);
            addCatenarySail(v, (float) (85.0 * Math.cos(rad)), 19.3f, (float) (93.0 * Math.sin(rad)),
                    Math.toRadians(90.0 - deg), 7.6f, 5.4f, 4.0f, 0.93f, 0.94f, 0.96f);
        }

        // 8) Green Gallery Crest Hillock + Hill Tent + Organic Multi-Lobe Lakatura Trees
        StandGeometrySpec greenSpec = SylhetStadiumBlueprint.getSpec(StandCategory.GREEN_GALLERY);
        addCurvedArcWall(v, greenSpec.getDegStart() - 2, greenSpec.getDegEnd() + 2, 66.5f, 73.5f, 0f, 1.35f, 18, 0.38f, 0.24f, 0.18f);
        addCatenarySail(v, -80f, 17.8f, -59.5f, 0.0, 7.0f, 6.8f, 3.6f, 0.93f, 0.94f, 0.96f);
        double[][] ridgeTrees = {{-108, 13.5, -58, 5.2}, {-116, 14.0, -40, 6.2}, {-102, 13.2, -74, 4.8},
                {-98, 13.4, -90, 5.8}, {-124, 11.8, -18, 6.5}, {122, 4.8, -46, 5.2}};
        for (double[] tr : ridgeTrees) {
            addTaperedCylinder(v, (float) tr[0], (float) tr[1], (float) tr[2], 0.4f, 0.3f, 4.0f, 6, 0.26f, 0.19f, 0.14f);
            addOctaSphere(v, (float) tr[0], (float) (tr[1] + 5.0), (float) tr[2], (float) tr[3], 0.11f, 0.32f, 0.16f);
        }

        // 9) Western Giant Curved Scoreboard & 4 Tapered Cylindrical Floodlight Towers
        addCurvedArcWall(v, 162.5, 175.5, 87.2f, 94.6f, 8.8f, 16.8f, 8, 0.14f, 0.17f, 0.23f);
        addCurvedArcWall(v, 163.0, 175.0, 86.2f, 93.6f, 9.2f, 16.4f, 8, 0.10f, 0.16f, 0.26f);
        for (double[] t : SylhetStadiumBlueprint.FLOODLIGHT_TOWERS) {
            float x = (float) t[0], yb = (float) t[1], z = (float) t[2], h = (float) t[3];
            addTaperedCylinder(v, x, yb, z, 1.10f, 0.55f, h, 10, 0.52f, 0.56f, 0.62f);
            addEllipticalDome(v, x, yb + h + 1.4f, z, 4.8f, 3.6f, 1.4f, 12, 0.99f, 0.96f, 0.84f);
        }

        // 10) Golden-Rim Perimeter & Upper LED Fascia
        addCurvedArcWall(v, 0, 360, 63.2f, 71.2f, 0.05f, 0.85f, 48, 0.06f, 0.08f, 0.12f);
        addCurvedArcWall(v, -56, 59, 76.6f, 84.6f, 8.45f, 9.30f, 24, 0.86f, 0.66f, 0.18f);

        staticVertexCount = v.size() / FLOATS_PER_VERTEX;
        staticBuffer = toFloatBuffer(v);
    }

    private void rebuildSeatMesh() {
        // Low-poly smooth-shaded ergonomic bucket seats batched in ONE VBO
        List<Float> v = new ArrayList<>(seats.size() * 96 * FLOATS_PER_VERTEX);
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
                scale = 1.18f;
            } else if (isRow) {
                r = 0.96f; g = 0.68f; b = 0.18f;
                scale = 1.08f;
            } else if (s.getStatus() == SeatStatus.BOOKED) {
                r = 0.11f; g = 0.12f; b = 0.15f;
            } else if (StandCategory.GREEN_GALLERY.name().equals(s.getStandCode())) {
                r = 0.18f; g = 0.42f; b = 0.22f;
            } else if (s.getStandCode().startsWith("GRAND_STAND")) {
                r = 0.46f; g = 0.34f; b = 0.24f;
            } else if (StandCategory.CLUB_HOUSE_UPPER.name().equals(s.getStandCode())) {
                r = 0.64f; g = 0.62f; b = 0.56f;
            } else if (s.getSeatNumber() % 7 <= 1) {
                r = 0.48f; g = 0.15f; b = 0.16f;
            } else {
                r = 0.14f; g = 0.35f; b = 0.23f;
            }

            float sx = (float) s.getPosX();
            float sy = (float) s.getPosY();
            float sz = (float) s.getPosZ();
            double rad = Math.atan2(-sx, -sz);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);

            if (StandCategory.GREEN_GALLERY.name().equals(s.getStandCode())) {
                addBucketMat(v, sx, sy, sz, cos, sin, scale, r, g, b);
            } else {
                addCurvedBucketChair(v, sx, sy, sz, cos, sin, scale, r, g, b);
            }
        }
        seatVertexCount = v.size() / FLOATS_PER_VERTEX;
        seatBuffer = toFloatBuffer(v);
    }

    // ---- Smooth Procedural Geometry & Normal Primitives ----

    private static void addCurvedBucketChair(
            List<Float> v, float sx, float sy, float sz, float cos, float sin,
            float sc, float r, float g, float b) {
        // 1) Round tapered pedestal tube
        addTaperedCylinder(v, sx, sy - 0.42f, sz, 0.12f * sc, 0.08f * sc, 0.38f, 6, r * 0.55f, g * 0.55f, b * 0.55f);
        // 2) Contoured rounded cushion top + waterfall drop lip
        addOrientedQuad(v, sx, sy, sz, cos, sin, -0.24f * sc, 0.03f * sc, -0.18f * sc, 0.24f * sc, 0.03f * sc, 0.20f * sc, r, g, b);
        addOrientedQuad(v, sx, sy, sz, cos, sin, -0.22f * sc, -0.06f * sc, 0.24f * sc, 0.22f * sc, 0.03f * sc, 0.20f * sc, r * 0.90f, g * 0.90f, b * 0.90f);
        // 3) Curved 3-panel wrap-around shell backrest (left wing, center scoop, right wing)
        addOrientedQuad(v, sx, sy, sz, cos, sin, -0.24f * sc, 0.02f * sc, -0.16f * sc, -0.09f * sc, 0.52f * sc, -0.22f * sc, r * 0.95f, g * 0.95f, b * 0.95f);
        addOrientedQuad(v, sx, sy, sz, cos, sin, -0.09f * sc, 0.02f * sc, -0.20f * sc, 0.09f * sc, 0.54f * sc, -0.24f * sc, r, g, b);
        addOrientedQuad(v, sx, sy, sz, cos, sin, 0.09f * sc, 0.02f * sc, -0.20f * sc, 0.24f * sc, 0.52f * sc, -0.18f * sc, r * 0.95f, g * 0.95f, b * 0.95f);
    }

    private static void addBucketMat(
            List<Float> v, float sx, float sy, float sz, float cos, float sin,
            float sc, float r, float g, float b) {
        addOrientedQuad(v, sx, sy, sz, cos, sin, -0.34f * sc, -0.18f, -0.28f * sc, 0.34f * sc, -0.16f, 0.28f * sc, r, g, b);
    }

    private static void addOrientedQuad(
            List<Float> v, float sx, float sy, float sz, float cos, float sin,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float r, float g, float b) {
        float wx0 = sx + x0 * cos + z0 * sin, wz0 = sz - x0 * sin + z0 * cos;
        float wx1 = sx + x1 * cos + z0 * sin, wz1 = sz - x1 * sin + z0 * cos;
        float wx2 = sx + x1 * cos + z1 * sin, wz2 = sz - x1 * sin + z1 * cos;
        float wx3 = sx + x0 * cos + z1 * sin, wz3 = sz - x0 * sin + z1 * cos;
        addQuadNorm(v, wx0, sy + y0, wz0, wx1, sy + y0, wz1, wx2, sy + y1, wz2, wx3, sy + y1, wz3, r, g, b);
    }

    private static void addRoadQuad(List<Float> v, float x0, float z0, float x1, float z1,
                                    float x2, float z2, float x3, float z3, boolean dash) {
        addQuadUp(v, x0, 0.03f, z0, x1, 0.03f, z1, x2, 0.03f, z2, x3, 0.03f, z3, 0.11f, 0.13f, 0.17f);
        if (dash) {
            float mx0 = (x0 + x1) * 0.5f, mz0 = (z0 + z1) * 0.5f;
            float mx1 = (x2 + x3) * 0.5f, mz1 = (z2 + z3) * 0.5f;
            float dx = -(mz1 - mz0), dz = mx1 - mx0;
            float len = Math.max(0.01f, (float) Math.hypot(dx, dz));
            dx = dx / len * 0.35f; dz = dz / len * 0.35f;
            addQuadUp(v, mx0 - dx, 0.04f, mz0 - dz, mx0 + dx, 0.04f, mz0 + dz,
                    mx1 + dx, 0.04f, mz1 + dz, mx1 - dx, 0.04f, mz1 - dz, 0.85f, 0.80f, 0.58f);
        }
    }

    private static void addHighwaySegment(List<Float> v, float x0, float z0, float x1, float z1, float width) {
        float dx = -(z1 - z0), dz = x1 - x0;
        float len = Math.max(1f, (float) Math.hypot(dx, dz));
        float nx = dx / len * (width * 0.5f), nz = dz / len * (width * 0.5f);
        int chunks = 12;
        for (int i = 0; i < chunks; i++) {
            float t0 = (float) i / chunks, t1 = (float) (i + 1) / chunks;
            float ax = x0 + (x1 - x0) * t0, az = z0 + (z1 - z0) * t0;
            float bx = x0 + (x1 - x0) * t1, bz = z0 + (z1 - z0) * t1;
            addRoadQuad(v, ax - nx, az - nz, ax + nx, az + nz, bx + nx, bz + nz, bx - nx, bz - nz, i % 2 == 0);
        }
    }

    private static void addParkingCourt(List<Float> v, float cx, float cz, float w, float d, int lines) {
        addQuadUp(v, cx - w * 0.5f, 0.03f, cz - d * 0.5f, cx - w * 0.5f, 0.03f, cz + d * 0.5f,
                cx + w * 0.5f, 0.03f, cz + d * 0.5f, cx + w * 0.5f, 0.03f, cz - d * 0.5f, 0.19f, 0.22f, 0.27f);
        for (int i = 0; i < lines; i++) {
            float lx = cx - w * 0.42f + (w * 0.84f) * ((float) i / Math.max(1, lines - 1));
            addQuadUp(v, lx - 0.15f, 0.045f, cz - d * 0.42f, lx - 0.15f, 0.045f, cz + d * 0.42f,
                    lx + 0.15f, 0.045f, cz + d * 0.42f, lx + 0.15f, 0.045f, cz - d * 0.42f, 0.78f, 0.82f, 0.86f);
        }
    }

    private static void addFlatDisc(List<Float> v, float cx, float y, float cz, float rx, float rz, int segs, float r, float g, float b) {
        for (int i = 0; i < segs; i++) {
            double a0 = 2.0 * Math.PI * i / segs;
            double a1 = 2.0 * Math.PI * (i + 1) / segs;
            addTri(v, cx, y, cz,
                    cx + (float) (rx * Math.cos(a0)), y, cz + (float) (rz * Math.sin(a0)),
                    cx + (float) (rx * Math.cos(a1)), y, cz + (float) (rz * Math.sin(a1)),
                    0, 1, 0, r, g, b);
        }
    }

    private static void addTaperedCylinder(List<Float> v, float cx, float yBot, float cz,
                                           float rBot, float rTop, float height, int segs, float r, float g, float b) {
        float yTop = yBot + height;
        for (int i = 0; i < segs; i++) {
            double a0 = 2.0 * Math.PI * i / segs;
            double a1 = 2.0 * Math.PI * (i + 1) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            addVert(v, cx + rBot * c0, yBot, cz + rBot * s0, c0, 0.1f, s0, r, g, b);
            addVert(v, cx + rBot * c1, yBot, cz + rBot * s1, c1, 0.1f, s1, r, g, b);
            addVert(v, cx + rTop * c1, yTop, cz + rTop * s1, c1, 0.1f, s1, r, g, b);

            addVert(v, cx + rBot * c0, yBot, cz + rBot * s0, c0, 0.1f, s0, r, g, b);
            addVert(v, cx + rTop * c1, yTop, cz + rTop * s1, c1, 0.1f, s1, r, g, b);
            addVert(v, cx + rTop * c0, yTop, cz + rTop * s0, c0, 0.1f, s0, r, g, b);
        }
    }

    private static void addEllipticalDome(List<Float> v, float cx, float yBase, float cz,
                                          float rx, float rz, float domeH, int segs, float r, float g, float b) {
        int rings = 2;
        for (int rg = 0; rg < rings; rg++) {
            double t0 = (double) rg / rings, t1 = (double) (rg + 1) / rings;
            float r0x = (float) (rx * t0), r0z = (float) (rz * t0);
            float r1x = (float) (rx * t1), r1z = (float) (rz * t1);
            float y0 = (float) (yBase + domeH * (1.0 - t0 * t0));
            float y1 = (float) (yBase + domeH * (1.0 - t1 * t1));
            for (int s = 0; s < segs; s++) {
                double a0 = 2.0 * Math.PI * s / segs;
                double a1 = 2.0 * Math.PI * (s + 1) / segs;
                addQuadUp(v,
                        cx + (float) (r0x * Math.cos(a0)), y0, cz + (float) (r0z * Math.sin(a0)),
                        cx + (float) (r1x * Math.cos(a0)), y1, cz + (float) (r1z * Math.sin(a0)),
                        cx + (float) (r1x * Math.cos(a1)), y1, cz + (float) (r1z * Math.sin(a1)),
                        cx + (float) (r0x * Math.cos(a1)), y0, cz + (float) (r0z * Math.sin(a1)),
                        r, g, b);
            }
        }
    }

    private static void addRoundedPavilionLoop(List<Float> v, float cx, float yBot, float cz,
                                               float halfFlatW, float endR, float height, int segs, float r, float g, float b) {
        float yTop = yBot + height;
        float flatHalf = Math.max(2f, halfFlatW - endR);
        for (int i = 0; i < segs; i++) {
            double a0 = 2.0 * Math.PI * i / segs;
            double a1 = 2.0 * Math.PI * (i + 1) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float x0 = cx + (c0 >= 0 ? 1f : -1f) * flatHalf + endR * c0, z0 = cz + endR * s0;
            float x1 = cx + (c1 >= 0 ? 1f : -1f) * flatHalf + endR * c1, z1 = cz + endR * s1;
            addQuadNorm(v, x0, yBot, z0, x1, yBot, z1, x1, yTop, z1, x0, yTop, z0, r, g, b);
        }
    }

    private static void addCurvedWall(List<Float> v, float x0, float x1, float zEnds, float zMid,
                                      float yBot, float yTop, int segs, float r, float g, float b) {
        for (int i = 0; i < segs; i++) {
            float t0 = (float) i / segs, t1 = (float) (i + 1) / segs;
            float xa = x0 + (x1 - x0) * t0, xb = x0 + (x1 - x0) * t1;
            float za = (float) (zEnds + (zMid - zEnds) * Math.sin(Math.PI * t0));
            float zb = (float) (zEnds + (zMid - zEnds) * Math.sin(Math.PI * t1));
            addQuadNorm(v, xa, yBot, za, xb, yBot, zb, xb, yTop, zb, xa, yTop, za, r, g, b);
        }
    }

    private static void addCurvedArcWall(List<Float> v, double deg0, double deg1, float rx, float rz,
                                         float yBot, float yTop, int segs, float r, float g, float b) {
        for (int i = 0; i < segs; i++) {
            double a0 = Math.toRadians(deg0 + (deg1 - deg0) * ((double) i / segs));
            double a1 = Math.toRadians(deg0 + (deg1 - deg0) * ((double) (i + 1) / segs));
            float x0 = (float) (rx * Math.cos(a0)), z0 = (float) (rz * Math.sin(a0));
            float x1 = (float) (rx * Math.cos(a1)), z1 = (float) (rz * Math.sin(a1));
            addQuadNorm(v, x0, yBot, z0, x1, yBot, z1, x1, yTop, z1, x0, yTop, z0, r, g, b);
        }
    }

    private static void addScallopedGrandStandRoof(List<Float> v, float xMin, float xMax, float zFront, float zBack, float baseY) {
        int uSegs = 33, vSegs = 4;
        for (int iv = 0; iv < vSegs; iv++) {
            float vt0 = (float) iv / vSegs, vt1 = (float) (iv + 1) / vSegs;
            for (int iu = 0; iu < uSegs; iu++) {
                float ut0 = (float) iu / uSegs, ut1 = (float) (iu + 1) / uSegs;
                float x0 = xMin + (xMax - xMin) * ut0, x1 = xMin + (xMax - xMin) * ut1;
                float z00 = roofZ(zFront, zBack, ut0, vt0), z10 = roofZ(zFront, zBack, ut1, vt0);
                float z01 = roofZ(zFront, zBack, ut0, vt1), z11 = roofZ(zFront, zBack, ut1, vt1);
                float y00 = roofY(baseY, ut0, vt0), y10 = roofY(baseY, ut1, vt0);
                float y01 = roofY(baseY, ut0, vt1), y11 = roofY(baseY, ut1, vt1);
                addQuadUp(v, x0, y00, z00, x0, y01, z01, x1, y11, z11, x1, y10, z10, 0.60f, 0.20f, 0.21f);
            }
        }
    }

    private static float roofZ(float zF, float zB, float ut, float vt) {
        return (float) (zF + (zB - zF) * vt + 1.8 * Math.exp(-Math.pow((ut - 0.5) * 3.0, 2)) * (1.0 - vt));
    }

    private static float roofY(float baseY, float ut, float vt) {
        double phase = ut * 11.0 * Math.PI;
        double wave = 0.65 * Math.abs(Math.sin(phase)) + 0.35 * 0.5 * (1.0 - Math.cos(2.0 * phase));
        double lift = 1.0 + 0.45 * Math.exp(-Math.pow((ut - 0.5) * 4.0, 2));
        return (float) (baseY + (1.0 - vt) * 1.4 + wave * 1.9 * lift * Math.sin(Math.PI * Math.min(1.0, vt * 1.15 + 0.15)));
    }

    private static void addCatenarySail(List<Float> v, float cx, float yBase, float cz, double rotYRad,
                                        float halfW, float halfD, float peakH, float r, float g, float b) {
        int segs = 12;
        float cos = (float) Math.cos(rotYRad), sin = (float) Math.sin(rotYRad);
        for (int ring = 0; ring < 2; ring++) {
            float rt0 = ring * 0.5f, rt1 = (ring + 1) * 0.5f;
            float sag0 = (float) (peakH * Math.pow(1.0 - rt0, 1.45));
            float sag1 = (float) (peakH * Math.pow(1.0 - rt1, 1.45));
            for (int s = 0; s < segs; s++) {
                double a0 = 2.0 * Math.PI * s / segs;
                double a1 = 2.0 * Math.PI * (s + 1) / segs;
                float lx00 = (float) (halfW * rt0 * Math.cos(a0)), lz00 = (float) (halfD * rt0 * Math.sin(a0));
                float lx10 = (float) (halfW * rt0 * Math.cos(a1)), lz10 = (float) (halfD * rt0 * Math.sin(a1));
                float lx01 = (float) (halfW * rt1 * Math.cos(a0)), lz01 = (float) (halfD * rt1 * Math.sin(a0));
                float lx11 = (float) (halfW * rt1 * Math.cos(a1)), lz11 = (float) (halfD * rt1 * Math.sin(a1));
                float sc0 = (ring == 1) ? -0.42f * (float) Math.abs(Math.sin(2.0 * a0)) : 0f;
                float sc1 = (ring == 1) ? -0.42f * (float) Math.abs(Math.sin(2.0 * a1)) : 0f;

                addQuadUp(v,
                        cx + lx00 * cos + lz00 * sin, yBase + sag0, cz - lx00 * sin + lz00 * cos,
                        cx + lx01 * cos + lz01 * sin, yBase + sag1 + sc0, cz - lx01 * sin + lz01 * cos,
                        cx + lx11 * cos + lz11 * sin, yBase + sag1 + sc1, cz - lx11 * sin + lz11 * cos,
                        cx + lx10 * cos + lz10 * sin, yBase + sag0, cz - lx10 * sin + lz10 * cos,
                        r, g, b);
            }
        }
    }

    private static void addOctaSphere(List<Float> v, float cx, float cy, float cz, float rad, float r, float g, float b) {
        float[] top = {cx, cy + rad, cz}, bot = {cx, cy - rad, cz};
        float[][] eq = {{cx + rad, cy, cz}, {cx, cy, cz + rad}, {cx - rad, cy, cz}, {cx, cy, cz - rad}};
        for (int i = 0; i < 4; i++) {
            float[] a = eq[i], d = eq[(i + 1) % 4];
            addTriNorm(v, top[0], top[1], top[2], a[0], a[1], a[2], d[0], d[1], d[2], r, g, b);
            addTriNorm(v, bot[0], bot[1], bot[2], d[0], d[1], d[2], a[0], a[1], a[2], r, g, b);
        }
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

    private static void addQuadUp(List<Float> out, float x0, float y0, float z0, float x1, float y1, float z1,
                                  float x2, float y2, float z2, float x3, float y3, float z3, float r, float g, float b) {
        addTriForceUp(out, x0, y0, z0, x1, y1, z1, x2, y2, z2, r, g, b);
        addTriForceUp(out, x0, y0, z0, x2, y2, z2, x3, y3, z3, r, g, b);
    }

    private static void addQuadNorm(List<Float> out, float x0, float y0, float z0, float x1, float y1, float z1,
                                    float x2, float y2, float z2, float x3, float y3, float z3, float r, float g, float b) {
        addTriNorm(out, x0, y0, z0, x1, y1, z1, x2, y2, z2, r, g, b);
        addTriNorm(out, x0, y0, z0, x2, y2, z2, x3, y3, z3, r, g, b);
    }

    private static void addTriForceUp(List<Float> out, float x0, float y0, float z0,
                                      float x1, float y1, float z1, float x2, float y2, float z2,
                                      float r, float g, float b) {
        float ax = x1 - x0, ay = y1 - y0, az = z1 - z0;
        float bx = x2 - x0, by = y2 - y0, bz = z2 - z0;
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        if (ny < 0f) { nx = -nx; ny = -ny; nz = -nz; }
        addTri(out, x0, y0, z0, x1, y1, z1, x2, y2, z2, nx, ny, nz, r, g, b);
    }

    private static void addTriNorm(List<Float> out, float x0, float y0, float z0,
                                   float x1, float y1, float z1, float x2, float y2, float z2,
                                   float r, float g, float b) {
        float ax = x1 - x0, ay = y1 - y0, az = z1 - z0;
        float bx = x2 - x0, by = y2 - y0, bz = z2 - z0;
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        addTri(out, x0, y0, z0, x1, y1, z1, x2, y2, z2, nx, ny, nz, r, g, b);
    }

    private static void addTri(List<Float> out, float x0, float y0, float z0,
                               float x1, float y1, float z1, float x2, float y2, float z2,
                               float nx, float ny, float nz, float r, float g, float b) {
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len > 1e-6f) { nx /= len; ny /= len; nz /= len; } else { nx = 0f; ny = 1f; nz = 0f; }
        addVert(out, x0, y0, z0, nx, ny, nz, r, g, b);
        addVert(out, x1, y1, z1, nx, ny, nz, r, g, b);
        addVert(out, x2, y2, z2, nx, ny, nz, r, g, b);
    }

    private static void addVert(List<Float> out, float x, float y, float z,
                                float nx, float ny, float nz, float r, float g, float b) {
        out.add(x); out.add(y); out.add(z);
        out.add(nx); out.add(ny); out.add(nz);
        out.add(r); out.add(g); out.add(b);
    }

    private static int compileShader(int type, String src) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, src);
        GLES20.glCompileShader(shader);
        return shader;
    }
}
