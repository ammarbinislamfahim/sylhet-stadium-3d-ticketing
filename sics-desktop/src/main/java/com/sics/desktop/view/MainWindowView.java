package com.sics.desktop.view;

import com.sics.desktop.controller.MainController;
import com.sics.server.db.DatabaseConfig;
import javafx.animation.AnimationTimer;
import javafx.scene.layout.StackPane;

/** Root JavaFX window container combining the 3D SubScene viewport and floating 2D HUD. */
public final class MainWindowView extends StackPane {

    private final Stadium3DView stadium3DView;
    private final HudOverlayView hudOverlayView;
    private final AnimationTimer frameTimer;
    private long lastNanos;

    public MainWindowView(MainController controller, DatabaseConfig config) {
        this.stadium3DView = new Stadium3DView(controller);
        this.hudOverlayView = new HudOverlayView(controller);

        stadium3DView.getSubScene().widthProperty().bind(widthProperty());
        stadium3DView.getSubScene().heightProperty().bind(heightProperty());

        getChildren().addAll(stadium3DView.getSubScene(), hudOverlayView);

        controller.setOnDataChanged(() -> {
            stadium3DView.rebuildSeats(controller.getModel().getSeats());
            hudOverlayView.refreshData();
        });
        controller.setOnSelectionChanged(() -> {
            stadium3DView.syncCamera();
            stadium3DView.refreshSeatHighlights();
            hudOverlayView.refreshSelection();
        });
        controller.setOnLightingChanged(() -> {
            stadium3DView.applyLightingMode(controller.getModel().getLightingMode());
            hudOverlayView.refreshSelection();
        });

        hudOverlayView.setOnOpenConnectionDialog(() -> ConnectionDialogView.show(controller, config));
        hudOverlayView.setOnOpenBookingDialog(() -> BookingDialogView.show(controller, () -> {
            stadium3DView.refreshSeatHighlights();
            hudOverlayView.refreshData();
        }));

        this.frameTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastNanos == 0L) {
                    lastNanos = now;
                    return;
                }
                double dt = (now - lastNanos) / 1_000_000_000.0;
                lastNanos = now;
                stadium3DView.stepLedScroll(dt);
                if (controller.getCameraRig().step(dt)) {
                    stadium3DView.syncCamera();
                    hudOverlayView.refreshSelection();
                }
            }
        };
        this.frameTimer.start();
    }

    public void stop() {
        frameTimer.stop();
    }
}
