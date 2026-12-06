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
            private double ledAccum;
            private double ballSimSec;

            @Override
            public void handle(long now) {
                if (lastNanos == 0L) {
                    lastNanos = now;
                    return;
                }
                double dt = Math.min(0.1, (now - lastNanos) / 1_000_000_000.0);
                lastNanos = now;
                if (controller.isBallSimActive()) {
                    ballSimSec += dt;
                    stadium3DView.stepBallSimulation(ballSimSec, true);
                } else {
                    stadium3DView.stepBallSimulation(0.0, false);
                }

                if (controller.getCameraRig().step(dt)) {
                    stadium3DView.syncCamera();
                    hudOverlayView.refreshSelection();
                } else if (!stadium3DView.isUserDragging()) {
                    // Throttle LED UV scroll to ~8Hz when idle to avoid 60Hz mesh buffer uploads
                    ledAccum += dt;
                    if (ledAccum >= 0.125) {
                        stadium3DView.stepLedScroll(ledAccum);
                        ledAccum = 0.0;
                    }
                }
            }
        };
        this.frameTimer.start();
    }

    public void stop() {
        frameTimer.stop();
    }
}
