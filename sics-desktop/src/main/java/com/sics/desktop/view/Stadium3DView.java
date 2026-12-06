package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandCategory;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.CameraPose;
import com.sics.core.stadium.CricketBallPhysics;
import com.sics.core.stadium.SylhetStadiumBlueprint;
import com.sics.desktop.controller.MainController;
import com.sics.desktop.model.LightingMode;
import javafx.collections.ObservableFloatArray;
import javafx.geometry.Point3D;
import javafx.scene.AmbientLight;
import javafx.scene.DirectionalLight;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.image.Image;
import javafx.scene.input.PickResult;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Low-GPU-footprint JavaFX 3D viewport:
 * - Renders all ~1,894 seats in 6 material-batched MeshViews (instead of 1,894 separate draw calls)
 * - Uses spatial PickResult point lookup for exact individual seat hover & selection
 * - Shades geometry with dual DirectionalLights for realistic architectural depth
 */
public final class Stadium3DView {

    private final MainController controller;
    private final SubScene subScene;
    private final PerspectiveCamera camera;
    private final Group worldGroup;
    private final Group batchedSeatsGroup;
    private final Group highlightSeatsGroup;
    private final AmbientLight ambientLight;
    private final DirectionalLight keyDirLight;
    private final DirectionalLight fillDirLight;
    private final Group floodlightLightsGroup;
    private final Group skyDomeGroup;
    private final Group ballSimGroup;
    private final javafx.scene.shape.Sphere[] ballTrailNodes = new javafx.scene.shape.Sphere[8];
    private final List<MeshView> scrollingLedRibbons = new ArrayList<>();

    private final TriangleMesh sculptedSeatMesh = SicsMeshFactory.createSculptedSeatMesh();
    private final TriangleMesh greenMatMesh = SicsMeshFactory.createGreenGalleryMatMesh();

    private final Map<SicsMeshFactory.SeatMaterialBucket, PhongMaterial> bucketMaterials =
            new EnumMap<>(SicsMeshFactory.SeatMaterialBucket.class);
    private final PhongMaterial rowHighlightMat;
    private final PhongMaterial selectedMat;

    private double lastMouseX;
    private double lastMouseY;
    private boolean dragging;
    private boolean pointerDown;
    private long lastHoverPickNanos;
    private String lastBatchKey = "";

    public Stadium3DView(MainController controller) {
        this.controller = controller;

        bucketMaterials.put(SicsMeshFactory.SeatMaterialBucket.VIP_TAN, new PhongMaterial(ThemeTokens.SEAT_TAN_VIP));
        bucketMaterials.put(SicsMeshFactory.SeatMaterialBucket.CHAMPAGNE, new PhongMaterial(ThemeTokens.SEAT_CHAMPAGNE));
        bucketMaterials.put(SicsMeshFactory.SeatMaterialBucket.SAGE, new PhongMaterial(ThemeTokens.SEAT_SAGE));
        bucketMaterials.put(SicsMeshFactory.SeatMaterialBucket.CRIMSON, new PhongMaterial(ThemeTokens.SEAT_CRIMSON));
        bucketMaterials.put(SicsMeshFactory.SeatMaterialBucket.LAWN_MAT, new PhongMaterial(ThemeTokens.SEAT_LAWN_MAT));
        bucketMaterials.put(SicsMeshFactory.SeatMaterialBucket.BOOKED, new PhongMaterial(ThemeTokens.SEAT_BOOKED));

        for (SicsMeshFactory.SeatMaterialBucket b : SicsMeshFactory.SeatMaterialBucket.values()) {
            bucketMaterials.get(b).setSpecularColor(b == SicsMeshFactory.SeatMaterialBucket.BOOKED
                    ? Color.rgb(60, 65, 76) : Color.rgb(180, 184, 192));
        }

        javafx.scene.image.WritableImage amberGlow = new javafx.scene.image.WritableImage(2, 2);
        for (int gx = 0; gx < 2; gx++) {
            for (int gy = 0; gy < 2; gy++) {
                amberGlow.getPixelWriter().setColor(gx, gy, Color.rgb(104, 76, 18));
            }
        }
        this.rowHighlightMat = new PhongMaterial(ThemeTokens.SEAT_ROW_GLOW);
        this.rowHighlightMat.setSpecularColor(Color.rgb(255, 224, 130));
        this.selectedMat = new PhongMaterial(ThemeTokens.SEAT_SELECTED_GOLD);
        this.selectedMat.setSpecularColor(Color.WHITE);
        this.selectedMat.setSelfIlluminationMap(amberGlow);

        this.worldGroup = new Group();
        this.worldGroup.getTransforms().add(new Rotate(180.0, Rotate.X_AXIS));

        this.batchedSeatsGroup = new Group();
        this.highlightSeatsGroup = new Group();
        this.ambientLight = new AmbientLight(Color.rgb(78, 86, 102));
        this.keyDirLight = new DirectionalLight(Color.rgb(248, 232, 206));
        this.keyDirLight.setDirection(new Point3D(0.45, -0.78, 0.35));
        this.fillDirLight = new DirectionalLight(Color.rgb(112, 134, 168));
        this.fillDirLight.setDirection(new Point3D(-0.45, -0.68, -0.50));
        this.floodlightLightsGroup = new Group();
        this.skyDomeGroup = new Group();
        this.ballSimGroup = createBallSimGroup();

        this.worldGroup.getChildren().addAll(
                ambientLight,
                keyDirLight,
                fillDirLight,
                floodlightLightsGroup,
                skyDomeGroup,
                SicsMeshFactory.buildStaticArchitectureGroup(scrollingLedRibbons),
                SicsMeshFactory.buildFloodlightTowers(),
                batchedSeatsGroup,
                highlightSeatsGroup,
                ballSimGroup
        );

        this.camera = new PerspectiveCamera(true);
        this.camera.setFieldOfView(46.0);
        this.camera.setNearClip(0.4);
        this.camera.setFarClip(1200.0);

        this.subScene = new SubScene(worldGroup, 1280, 760, true, SceneAntialiasing.DISABLED);
        this.subScene.setCamera(camera);
        applyLightingMode(controller.getModel().getLightingMode());
        installMouseInteractions();
        syncCamera();
    }

    public SubScene getSubScene() {
        return subScene;
    }

    public void rebuildSeats(List<Seat> seats) {
        lastBatchKey = "";
        refreshSeatHighlights();
    }

    public void refreshSeatHighlights() {
        highlightSeatsGroup.getChildren().clear();
        Seat hovered = controller.getModel().getHoveredSeat();
        Seat selected = controller.getModel().getSelectedSeat();
        String standFilter = controller.getModel().getActiveStandFilter();

        // Only exclude clicked selected/row seats from the static batches (hovering triggers 0 batch rebuilds!)
        String batchKey = selected == null
                ? "NONE:" + controller.getModel().getSeats().size()
                : selected.getStandCode() + ":" + selected.getBlockLabel() + ":" + selected.getRowLabel() + ":" + selected.getId();

        Set<Long> excludeIds = new HashSet<>();
        List<Seat> seats = controller.getModel().getSeats();
        if (selected != null) {
            for (Seat s : seats) {
                boolean isSel = s.getId() == selected.getId();
                boolean isRow = s.getStandCode().equals(selected.getStandCode())
                        && s.getBlockLabel().equals(selected.getBlockLabel())
                        && s.getRowLabel().equals(selected.getRowLabel())
                        && s.getStatus() == SeatStatus.AVAILABLE;
                if (isSel || isRow) {
                    excludeIds.add(s.getId());
                }
            }
        }

        if (!batchKey.equals(lastBatchKey)) {
            lastBatchKey = batchKey;
            batchedSeatsGroup.getChildren().clear();
            batchedSeatsGroup.getChildren().addAll(
                    SicsMeshFactory.buildBatchedSeatMeshes(seats, bucketMaterials, excludeIds).values());
        }

        for (Seat s : seats) {
            boolean inExclude = excludeIds.contains(s.getId());
            boolean isSelected = selected != null && s.getId() == selected.getId();
            boolean isHovered = hovered != null && s.getId() == hovered.getId();
            boolean isStandCue = !inExclude && standFilter != null && selected == null && hovered == null
                    && s.getStandCode().equals(standFilter)
                    && s.getStatus() == SeatStatus.AVAILABLE
                    && s.getSeatNumber() % 3 == 1;

            if (inExclude) {
                boolean isGreen = StandCategory.GREEN_GALLERY.name().equals(s.getStandCode());
                MeshView hl = new MeshView(isGreen ? greenMatMesh : sculptedSeatMesh);
                hl.setCullFace(CullFace.NONE);
                hl.setTranslateX(s.getPosX());
                hl.setTranslateY(s.getPosY());
                hl.setTranslateZ(s.getPosZ());
                hl.setRotationAxis(Rotate.Y_AXIS);
                hl.setRotate(Math.toDegrees(Math.atan2(-s.getPosX(), -s.getPosZ())));
                double sc = isSelected ? 1.14 : 1.04;
                hl.setScaleX(sc);
                hl.setScaleY(sc);
                hl.setScaleZ(sc);
                hl.setMaterial(isSelected ? selectedMat : rowHighlightMat);
                hl.setUserData(s);
                highlightSeatsGroup.getChildren().add(hl);
            } else if (isHovered || isStandCue) {
                // Non-overlapping golden aura floor pad underneath (zero Z-fighting!)
                javafx.scene.shape.Cylinder pad = new javafx.scene.shape.Cylinder(isHovered ? 0.44 : 0.32, 0.04, 12);
                pad.setTranslateX(s.getPosX());
                pad.setTranslateY(s.getPosY() - 0.39);
                pad.setTranslateZ(s.getPosZ());
                pad.setMaterial(isHovered ? selectedMat : rowHighlightMat);
                pad.setUserData(s);
                highlightSeatsGroup.getChildren().add(pad);
            }
        }
    }

    private Group createBallSimGroup() {
        Group g = new Group();
        g.setVisible(false);
        g.setMouseTransparent(true);

        PhongMaterial cricketBallMat = new PhongMaterial(Color.rgb(220, 38, 38));
        cricketBallMat.setSpecularColor(Color.WHITE);
        javafx.scene.image.WritableImage ballGlow = new javafx.scene.image.WritableImage(2, 2);
        for (int gx = 0; gx < 2; gx++) {
            for (int gy = 0; gy < 2; gy++) {
                ballGlow.getPixelWriter().setColor(gx, gy, Color.rgb(180, 48, 36));
            }
        }
        cricketBallMat.setSelfIlluminationMap(ballGlow);

        PhongMaterial trailMat = new PhongMaterial(Color.rgb(56, 189, 248));
        javafx.scene.image.WritableImage trailGlow = new javafx.scene.image.WritableImage(2, 2);
        for (int gx = 0; gx < 2; gx++) {
            for (int gy = 0; gy < 2; gy++) {
                trailGlow.getPixelWriter().setColor(gx, gy, Color.rgb(56, 189, 248));
            }
        }
        trailMat.setSelfIlluminationMap(trailGlow);

        for (int i = 0; i < ballTrailNodes.length; i++) {
            double r = (i == 0) ? 0.36 : Math.max(0.10, 0.24 - i * 0.02);
            javafx.scene.shape.Sphere sp = new javafx.scene.shape.Sphere(r, 10);
            sp.setMaterial(i == 0 ? cricketBallMat : trailMat);
            ballTrailNodes[i] = sp;
            g.getChildren().add(sp);
        }
        return g;
    }

    public void stepBallSimulation(double simTimeSec, boolean active) {
        if (ballSimGroup.isVisible() != active) {
            ballSimGroup.setVisible(active);
        }
        if (!active) return;

        Seat sel = controller.getModel().getSelectedSeat();
        double biasX = sel != null ? sel.getPosX() : 22.0;
        double biasZ = sel != null ? sel.getPosZ() : 78.0;
        for (int i = 0; i < ballTrailNodes.length; i++) {
            double t = Math.max(0.0, simTimeSec - i * 0.06);
            double[] p = CricketBallPhysics.sampleBallPosition(t, biasX, biasZ);
            ballTrailNodes[i].setTranslateX(p[0]);
            ballTrailNodes[i].setTranslateY(p[1]);
            ballTrailNodes[i].setTranslateZ(p[2]);
        }
    }

    public void stepLedScroll(double dtSeconds) {
        float shift = (float) (dtSeconds * 0.065);
        for (MeshView ribbon : scrollingLedRibbons) {
            if (ribbon.getMesh() instanceof TriangleMesh tm) {
                ObservableFloatArray tex = tm.getTexCoords();
                for (int i = 0; i < tex.size(); i += 2) {
                    float u = tex.get(i) + shift;
                    if (u > 10.0f) u -= 10.0f;
                    tex.set(i, u);
                }
            }
        }
    }

    public boolean isUserDragging() {
        return pointerDown;
    }

    public void applyLightingMode(LightingMode mode) {
        floodlightLightsGroup.getChildren().clear();
        skyDomeGroup.getChildren().setAll(SicsMeshFactory.buildAtmosphericSkyDome(mode));
        if (mode == LightingMode.FLOODLIT_NIGHT) {
            subScene.setFill(ThemeTokens.SKY_NIGHT);
            ambientLight.setColor(Color.rgb(92, 100, 118));
            keyDirLight.setColor(Color.rgb(250, 232, 206));
            fillDirLight.setColor(Color.rgb(118, 140, 176));
        } else {
            subScene.setFill(ThemeTokens.SKY_DAY);
            ambientLight.setColor(Color.rgb(142, 148, 158));
            keyDirLight.setColor(Color.rgb(255, 248, 232));
            fillDirLight.setColor(Color.rgb(164, 188, 216));
        }
    }

    public void syncCamera() {
        CameraPose pose = controller.getCameraRig().getCurrentPose();
        camera.getTransforms().setAll(
                new Translate(pose.getX(), -pose.getY(), -pose.getZ()),
                new Rotate(pose.getYawDeg(), Rotate.Y_AXIS),
                new Rotate(pose.getPitchDeg(), Rotate.X_AXIS)
        );
    }

    private void installMouseInteractions() {
        subScene.setOnMousePressed(e -> {
            lastMouseX = e.getSceneX();
            lastMouseY = e.getSceneY();
            dragging = false;
            pointerDown = true;
        });

        subScene.setOnMouseReleased(e -> pointerDown = false);

        subScene.setOnMouseDragged(e -> {
            double dx = e.getSceneX() - lastMouseX;
            double dy = e.getSceneY() - lastMouseY;
            if (Math.hypot(dx, dy) > 2.5) {
                dragging = true;
            }
            lastMouseX = e.getSceneX();
            lastMouseY = e.getSceneY();

            if (controller.getCameraRig().getMode() == CameraMode.OVERVIEW) {
                controller.getCameraRig().orbitOverview(dx * 0.35, -dy * 0.25);
            } else if (controller.getCameraRig().getMode() == CameraMode.BLOCK_SELECT) {
                controller.getCameraRig().panBlockSelect(-dx * 0.22, dy * 0.18);
            } else if (controller.getCameraRig().getMode() == CameraMode.SEAT_FIRST_PERSON) {
                controller.getCameraRig().panFirstPerson(-dx * 0.25, dy * 0.22);
            }
            syncCamera();
        });

        subScene.setOnScroll(e -> {
            controller.getCameraRig().zoomOverview(-e.getDeltaY() * 0.25);
            syncCamera();
        });

        subScene.setOnMouseMoved(e -> {
            CameraMode mode = controller.getCameraRig().getMode();
            if (mode == CameraMode.OVERVIEW || mode == CameraMode.FLY_TO_OVERVIEW) {
                return;
            }
            long now = System.nanoTime();
            if (now - lastHoverPickNanos < 32_000_000L) {
                return;
            }
            lastHoverPickNanos = now;
            Seat seat = extractSeat(e.getPickResult(), false);
            if (seat != controller.getModel().getHoveredSeat()) {
                controller.hoverSeat(seat);
            }
        });

        subScene.setOnMouseClicked(e -> {
            if (dragging) return;
            Seat seat = extractSeat(e.getPickResult(), true);
            if (seat != null) {
                controller.clickSeatIn3D(seat);
            }
        });
    }

    private Seat extractSeat(PickResult result, boolean allowStandSnap) {
        if (result == null) return null;
        Node node = result.getIntersectedNode();
        if (node == null) return null;
        if (node.getUserData() instanceof Seat seat) {
            return seat;
        }
        Point3D localHit = result.getIntersectedPoint();
        if (localHit == null) return null;
        Point3D worldHit = worldGroup.sceneToLocal(node.localToScene(localHit));
        if (worldHit == null) return null;

        boolean isOverview = controller.getCameraRig().getMode() == CameraMode.OVERVIEW
                || controller.getCameraRig().getMode() == CameraMode.FLY_TO_OVERVIEW;

        if (node.getParent() == batchedSeatsGroup) {
            return SicsMeshFactory.findNearestSeat(
                    controller.getModel().getSeats(), worldHit.getX(), worldHit.getY(), worldHit.getZ(),
                    isOverview ? 8.0 : 2.2);
        }

        // In Overview (or when clicking a riser terrace/step inside a stand), snap cleanly to nearest block seat!
        if (allowStandSnap && ("STAND_SURFACE".equals(node.getUserData()) || isOverview)) {
            double distFromCenter = Math.hypot(worldHit.getX(), worldHit.getZ());
            if (distFromCenter >= 64.0 && distFromCenter <= 106.0) {
                return SicsMeshFactory.findNearestSeat(
                        controller.getModel().getSeats(), worldHit.getX(), worldHit.getY(), worldHit.getZ(),
                        isOverview ? 14.0 : 2.8);
            }
        }
        return null;
    }
}
