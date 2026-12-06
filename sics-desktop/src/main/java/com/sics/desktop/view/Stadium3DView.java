package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandCategory;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.CameraPose;
import com.sics.core.stadium.SylhetStadiumBlueprint;
import com.sics.desktop.controller.MainController;
import com.sics.desktop.model.LightingMode;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.input.PickResult;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Interactive JavaFX 3D viewport rendering Sylhet International Cricket Stadium and clickable seats.
 */
public final class Stadium3DView {

    private final MainController controller;
    private final SubScene subScene;
    private final PerspectiveCamera camera;
    private final Group worldGroup;
    private final Group seatsGroup;
    private final AmbientLight ambientLight;
    private final Group floodlightBeamsGroup;
    private final Map<Long, Box> seatNodes = new HashMap<>();

    private final PhongMaterial greenSeatMat = new PhongMaterial(Color.rgb(34, 138, 66));
    private final PhongMaterial redSeatMat = new PhongMaterial(Color.rgb(184, 44, 42));
    private final PhongMaterial creamSeatMat = new PhongMaterial(Color.rgb(220, 224, 206));
    private final PhongMaterial grassSpotMat = new PhongMaterial(Color.rgb(92, 178, 72));
    private final PhongMaterial bookedMat = new PhongMaterial(Color.rgb(90, 94, 98));
    private final PhongMaterial rowHighlightMat = new PhongMaterial(Color.rgb(245, 174, 40));
    private final PhongMaterial selectedMat = new PhongMaterial(Color.rgb(255, 212, 54));

    private double lastMouseX;
    private double lastMouseY;
    private boolean dragging;

    public Stadium3DView(MainController controller) {
        this.controller = controller;

        this.worldGroup = new Group();
        // Map world (x, y_up, z) cleanly into JavaFX Y-down space while keeping right-handed winding
        this.worldGroup.getTransforms().add(new Rotate(180.0, Rotate.X_AXIS));

        this.seatsGroup = new Group();
        this.ambientLight = new AmbientLight(Color.rgb(205, 210, 205));
        this.floodlightBeamsGroup = new Group();

        PointLight sunLight = new PointLight(Color.rgb(255, 248, 232));
        sunLight.setTranslateX(-95);
        sunLight.setTranslateY(165);
        sunLight.setTranslateZ(-65);

        this.worldGroup.getChildren().addAll(
                ambientLight,
                sunLight,
                floodlightBeamsGroup,
                SicsMeshFactory.buildStaticArchitectureGroup(),
                SicsMeshFactory.buildFloodlightTowers(),
                seatsGroup
        );

        this.camera = new PerspectiveCamera(true);
        this.camera.setFieldOfView(46.0);
        this.camera.setNearClip(0.5);
        this.camera.setFarClip(800.0);

        this.subScene = new SubScene(worldGroup, 1280, 760, true, SceneAntialiasing.BALANCED);
        this.subScene.setCamera(camera);
        applyLightingMode(LightingMode.DAYLIGHT);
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
            Box seatMesh = new Box(0.95, 0.72, 0.95);
            seatMesh.setTranslateX(s.getPosX());
            seatMesh.setTranslateY(s.getPosY());
            seatMesh.setTranslateZ(s.getPosZ());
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
            Box node = seatNodes.get(s.getId());
            if (node == null) continue;
            node.setUserData(s);

            if (selected != null && s.getId() == selected.getId()) {
                node.setMaterial(selectedMat);
                node.setScaleX(1.38);
                node.setScaleY(1.45);
                node.setScaleZ(1.38);
            } else if (hovered != null && s.getId() == hovered.getId()) {
                node.setMaterial(selectedMat);
                node.setScaleX(1.25);
                node.setScaleY(1.30);
                node.setScaleZ(1.25);
            } else if (selected != null
                    && s.getStandCode().equals(selected.getStandCode())
                    && s.getBlockLabel().equals(selected.getBlockLabel())
                    && s.getRowLabel().equals(selected.getRowLabel())
                    && s.getStatus() == SeatStatus.AVAILABLE) {
                node.setMaterial(rowHighlightMat);
                node.setScaleX(1.12);
                node.setScaleY(1.12);
                node.setScaleZ(1.12);
            } else if (s.getStatus() == SeatStatus.BOOKED) {
                node.setMaterial(bookedMat);
                node.setScaleX(0.92);
                node.setScaleY(0.85);
                node.setScaleZ(0.92);
            } else if (standFilter != null && s.getStandCode().equals(standFilter)) {
                node.setMaterial(rowHighlightMat);
                node.setScaleX(1.08);
                node.setScaleY(1.08);
                node.setScaleZ(1.08);
            } else {
                node.setMaterial(baseMaterialForSeat(s));
                node.setScaleX(1.0);
                node.setScaleY(1.0);
                node.setScaleZ(1.0);
            }
        }
    }

    public void applyLightingMode(LightingMode mode) {
        floodlightBeamsGroup.getChildren().clear();
        if (mode == LightingMode.FLOODLIT_NIGHT) {
            subScene.setFill(Color.rgb(11, 16, 26));
            ambientLight.setColor(Color.rgb(88, 96, 114));
            for (double[] tower : SylhetStadiumBlueprint.FLOODLIGHT_TOWERS) {
                PointLight pl = new PointLight(Color.rgb(255, 248, 224));
                pl.setTranslateX(tower[0]);
                pl.setTranslateY(tower[1] + tower[3] + 1.0);
                pl.setTranslateZ(tower[2]);
                floodlightBeamsGroup.getChildren().add(pl);
            }
        } else {
            subScene.setFill(Color.rgb(166, 206, 232));
            ambientLight.setColor(Color.rgb(205, 210, 205));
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
        if (StandCategory.CLUB_HOUSE_UPPER.name().equals(s.getStandCode())
                || s.getStandCode().startsWith("GRAND_STAND_UPPER")) {
            return creamSeatMat;
        }
        // Bangladesh flag red-and-green stadium seating motif
        return (s.getSeatNumber() % 7 == 0 || s.getSeatNumber() % 7 == 1) ? redSeatMat : greenSeatMat;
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
                controller.selectSeat(seat);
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
