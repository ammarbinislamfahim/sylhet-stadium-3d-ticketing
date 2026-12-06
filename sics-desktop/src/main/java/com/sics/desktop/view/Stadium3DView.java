package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandCategory;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.CameraPose;
import com.sics.core.stadium.SylhetStadiumBlueprint;
import com.sics.desktop.controller.MainController;
import com.sics.desktop.model.LightingMode;
import javafx.collections.ObservableFloatArray;
import javafx.scene.AmbientLight;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Interactive JavaFX 3D viewport rendering SICS with upright sculpted chairs,
 * exact stepped risers, scrolling LED fascia ribbons, and Nocturnal Architectural lighting.
 */
public final class Stadium3DView {

    private final MainController controller;
    private final SubScene subScene;
    private final PerspectiveCamera camera;
    private final Group worldGroup;
    private final Group seatsGroup;
    private final AmbientLight ambientLight;
    private final Group floodlightLightsGroup;
    private final List<MeshView> scrollingLedRibbons = new ArrayList<>();
    private final Map<Long, MeshView> seatNodes = new HashMap<>();

    private final TriangleMesh sculptedSeatMesh = SicsMeshFactory.createSculptedSeatMesh();
    private final TriangleMesh greenMatMesh = SicsMeshFactory.createGreenGalleryMatMesh();

    private final PhongMaterial tanSeatMat = new PhongMaterial(ThemeTokens.SEAT_TAN_VIP);
    private final PhongMaterial sageSeatMat = new PhongMaterial(ThemeTokens.SEAT_SAGE);
    private final PhongMaterial crimsonSeatMat = new PhongMaterial(ThemeTokens.SEAT_CRIMSON);
    private final PhongMaterial champagneSeatMat = new PhongMaterial(ThemeTokens.SEAT_CHAMPAGNE);
    private final PhongMaterial grassSpotMat = new PhongMaterial(ThemeTokens.SEAT_LAWN_MAT);
    private final PhongMaterial bookedMat = new PhongMaterial(ThemeTokens.SEAT_BOOKED);
    private final PhongMaterial rowHighlightMat;
    private final PhongMaterial selectedMat;

    private double lastMouseX;
    private double lastMouseY;
    private boolean dragging;

    public Stadium3DView(MainController controller) {
        this.controller = controller;

        Image amberGlow = SicsMeshFactory.createLedBannerTexture(64, 64, " ");
        this.rowHighlightMat = new PhongMaterial(ThemeTokens.SEAT_ROW_GLOW);
        this.rowHighlightMat.setSpecularColor(Color.rgb(255, 224, 130));
        this.selectedMat = new PhongMaterial(ThemeTokens.SEAT_SELECTED_GOLD);
        this.selectedMat.setSpecularColor(Color.WHITE);
        this.selectedMat.setSelfIlluminationMap(amberGlow);

        this.worldGroup = new Group();
        this.worldGroup.getTransforms().add(new Rotate(180.0, Rotate.X_AXIS));

        this.seatsGroup = new Group();
        this.ambientLight = new AmbientLight(Color.rgb(112, 118, 128));
        this.floodlightLightsGroup = new Group();

        PointLight keyLight = new PointLight(Color.rgb(255, 240, 214));
        keyLight.setTranslateX(-95);
        keyLight.setTranslateY(165);
        keyLight.setTranslateZ(-65);

        this.worldGroup.getChildren().addAll(
                ambientLight,
                keyLight,
                floodlightLightsGroup,
                SicsMeshFactory.buildStaticArchitectureGroup(scrollingLedRibbons),
                SicsMeshFactory.buildFloodlightTowers(),
                seatsGroup
        );

        this.camera = new PerspectiveCamera(true);
        this.camera.setFieldOfView(46.0);
        this.camera.setNearClip(0.4);
        this.camera.setFarClip(850.0);

        this.subScene = new SubScene(worldGroup, 1280, 760, true, SceneAntialiasing.BALANCED);
        this.subScene.setCamera(camera);
        applyLightingMode(controller.getModel().getLightingMode());
        installMouseInteractions();
        syncCamera();
    }

    public SubScene getSubScene() {
        return subScene;
    }

    public void rebuildSeats(List<Seat> seats) {
        seatsGroup.getChildren().clear();
        seatNodes.clear();

        for (Seat s : seats) {
            boolean isGreen = StandCategory.GREEN_GALLERY.name().equals(s.getStandCode());
            MeshView seatMesh = new MeshView(isGreen ? greenMatMesh : sculptedSeatMesh);
            seatMesh.setCullFace(CullFace.NONE);
            seatMesh.setTranslateX(s.getPosX());
            seatMesh.setTranslateY(s.getPosY());
            seatMesh.setTranslateZ(s.getPosZ());
            // Rotate strictly around Y_AXIS so seats stay upright and face the center pitch
            seatMesh.setRotationAxis(Rotate.Y_AXIS);
            double facingDeg = Math.toDegrees(Math.atan2(-s.getPosX(), -s.getPosZ()));
            seatMesh.setRotate(facingDeg);
            seatMesh.setUserData(s);
            seatNodes.put(s.getId(), seatMesh);
            seatsGroup.getChildren().add(seatMesh);
        }
        refreshSeatHighlights();
    }

    public void refreshSeatHighlights() {
        Seat hovered = controller.getModel().getHoveredSeat();
        Seat selected = controller.getModel().getSelectedSeat();
        String standFilter = controller.getModel().getActiveStandFilter();

        for (Seat s : controller.getModel().getSeats()) {
            MeshView node = seatNodes.get(s.getId());
            if (node == null) continue;
            node.setUserData(s);

            if (selected != null && s.getId() == selected.getId()) {
                node.setMaterial(selectedMat);
                node.setScaleX(1.22);
                node.setScaleY(1.25);
                node.setScaleZ(1.22);
            } else if (hovered != null && s.getId() == hovered.getId()) {
                node.setMaterial(selectedMat);
                node.setScaleX(1.16);
                node.setScaleY(1.18);
                node.setScaleZ(1.16);
            } else if (selected != null
                    && s.getStandCode().equals(selected.getStandCode())
                    && s.getBlockLabel().equals(selected.getBlockLabel())
                    && s.getRowLabel().equals(selected.getRowLabel())
                    && s.getStatus() == SeatStatus.AVAILABLE) {
                node.setMaterial(rowHighlightMat);
                node.setScaleX(1.08);
                node.setScaleY(1.10);
                node.setScaleZ(1.08);
            } else if (hovered != null
                    && s.getStandCode().equals(hovered.getStandCode())
                    && s.getBlockLabel().equals(hovered.getBlockLabel())
                    && s.getStatus() == SeatStatus.AVAILABLE) {
                node.setMaterial(rowHighlightMat);
                node.setScaleX(1.04);
                node.setScaleY(1.04);
                node.setScaleZ(1.04);
            } else if (s.getStatus() == SeatStatus.BOOKED) {
                node.setMaterial(bookedMat);
                node.setScaleX(0.95);
                node.setScaleY(0.92);
                node.setScaleZ(0.95);
            } else if (standFilter != null && s.getStandCode().equals(standFilter)) {
                node.setMaterial(rowHighlightMat);
                node.setScaleX(1.05);
                node.setScaleY(1.05);
                node.setScaleZ(1.05);
            } else {
                node.setMaterial(baseMaterialForSeat(s));
                node.setScaleX(1.0);
                node.setScaleY(1.0);
                node.setScaleZ(1.0);
            }
        }
    }

    public void stepLedScroll(double dtSeconds) {
        float shift = (float) (dtSeconds * 0.085);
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

    public void applyLightingMode(LightingMode mode) {
        floodlightLightsGroup.getChildren().clear();
        if (mode == LightingMode.FLOODLIT_NIGHT) {
            subScene.setFill(ThemeTokens.SKY_NIGHT);
            ambientLight.setColor(Color.rgb(94, 100, 114));
            for (double[] tower : SylhetStadiumBlueprint.FLOODLIGHT_TOWERS) {
                PointLight pl = new PointLight(Color.rgb(255, 244, 214));
                pl.setTranslateX(tower[0] * 0.85);
                pl.setTranslateY(tower[1] + tower[3]);
                pl.setTranslateZ(tower[2] * 0.85);
                floodlightLightsGroup.getChildren().add(pl);
            }
        } else {
            subScene.setFill(ThemeTokens.SKY_DAY);
            ambientLight.setColor(Color.rgb(202, 206, 202));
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

    private PhongMaterial baseMaterialForSeat(Seat s) {
        if (StandCategory.GREEN_GALLERY.name().equals(s.getStandCode())) {
            return grassSpotMat;
        }
        if (s.getStandCode().startsWith("GRAND_STAND")) {
            return tanSeatMat;
        }
        if (StandCategory.CLUB_HOUSE_UPPER.name().equals(s.getStandCode())) {
            return champagneSeatMat;
        }
        return (s.getSeatNumber() % 7 == 0 || s.getSeatNumber() % 7 == 1) ? crimsonSeatMat : sageSeatMat;
    }

    private void installMouseInteractions() {
        subScene.setOnMousePressed(e -> {
            lastMouseX = e.getSceneX();
            lastMouseY = e.getSceneY();
            dragging = false;
        });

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
            Seat seat = extractSeat(e.getPickResult());
            if (seat != controller.getModel().getHoveredSeat()) {
                controller.hoverSeat(seat);
            }
        });

        subScene.setOnMouseClicked(e -> {
            if (dragging) return;
            Seat seat = extractSeat(e.getPickResult());
            if (seat != null) {
                controller.clickSeatIn3D(seat);
            }
        });
    }

    private static Seat extractSeat(PickResult result) {
        if (result == null) return null;
        Node node = result.getIntersectedNode();
        if (node != null && node.getUserData() instanceof Seat seat) {
            return seat;
        }
        return null;
    }
}
