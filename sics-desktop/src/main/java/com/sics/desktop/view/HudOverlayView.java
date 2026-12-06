package com.sics.desktop.view;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandSection;
import com.sics.core.stadium.CameraMode;
import com.sics.desktop.controller.MainController;
import com.sics.desktop.model.LightingMode;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;

/**
 * Minimalist dark-glass HUD matching the reference video: unobstructed 3D stadium viewport,
 * crisp corner labels, collapsible stand-price drawer, and sleek bottom seat-price pill.
 */
public final class HudOverlayView extends BorderPane {

    private final MainController controller;
    private final Label statusBadge = new Label();
    private final ComboBox<MatchEvent> matchCombo = new ComboBox<>();
    private final Button standsToggleBtn = new Button("Stands & Prices");
    private final Button lightingButton = new Button("Daylight");
    private final Button connectionButton = new Button("DB");
    private final FlowPane standChipRow = new FlowPane(6, 6);

    private final HBox bottomPill = new HBox(12);
    private final Label seatSummaryLabel = new Label("Hover or click any stand/seat to inspect 3D sightline & BDT price");
    private final Label priceBadgeLabel = new Label("৳200 – ৳2,000");
    private final Button backButton = new Button("Overview");
    private final Button bookButton = new Button("Select Seat");

    private Runnable onOpenConnectionDialog = () -> {};
    private Runnable onOpenBookingDialog = () -> {};
    private boolean updatingMatches;
    private boolean standsExpanded = false;

    public HudOverlayView(MainController controller) {
        this.controller = controller;
        setPickOnBounds(false);
        setPadding(new Insets(14, 18, 18, 18));

        setTop(buildTopBar());
        setBottom(buildBottomBar());
    }

    public void setOnOpenConnectionDialog(Runnable handler) { this.onOpenConnectionDialog = handler; }
    public void setOnOpenBookingDialog(Runnable handler) { this.onOpenBookingDialog = handler; }

    private VBox buildTopBar() {
        Label venueTitle = new Label("SYLHET INTERNATIONAL CRICKET STADIUM");
        venueTitle.setStyle("-fx-text-fill: #f8fafc; -fx-font-size: 13px; -fx-font-weight: bold; -fx-letter-spacing: 0.8px;");

        statusBadge.setStyle("-fx-background-color: rgba(15, 20, 28, 0.72); -fx-text-fill: #86efac; "
                + "-fx-padding: 3 8 3 8; -fx-background-radius: 10; -fx-font-size: 10px;");

        connectionButton.setStyle("-fx-background-color: rgba(255,255,255,0.12); -fx-text-fill: #e2e8f0; "
                + "-fx-background-radius: 10; -fx-padding: 3 8 3 8; -fx-font-size: 10px; -fx-cursor: hand;");
        connectionButton.setOnAction(e -> onOpenConnectionDialog.run());

        HBox leftMeta = new HBox(6, statusBadge, connectionButton);
        leftMeta.setAlignment(Pos.CENTER_LEFT);
        VBox leftBox = new VBox(4, venueTitle, leftMeta);

        matchCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(MatchEvent m) {
                return m == null ? "" : m.getTitle().toUpperCase();
            }
            @Override
            public MatchEvent fromString(String s) { return null; }
        });
        matchCombo.setStyle("-fx-background-color: rgba(15, 20, 28, 0.78); -fx-text-fill: #f8fafc; "
                + "-fx-font-size: 11px; -fx-background-radius: 10;");
        matchCombo.setOnAction(e -> {
            if (!updatingMatches && matchCombo.getValue() != null) {
                controller.selectMatchAsync(matchCombo.getValue());
            }
        });

        standsToggleBtn.setStyle("-fx-background-color: rgba(245, 158, 11, 0.20); -fx-text-fill: #fcd34d; "
                + "-fx-border-color: rgba(245, 158, 11, 0.55); -fx-border-radius: 12; -fx-background-radius: 12; "
                + "-fx-padding: 5 11 5 11; -fx-font-size: 11px; -fx-font-weight: bold; -fx-cursor: hand;");
        standsToggleBtn.setOnAction(e -> {
            standsExpanded = !standsExpanded;
            standChipRow.setVisible(standsExpanded);
            standChipRow.setManaged(standsExpanded);
        });

        lightingButton.setStyle("-fx-background-color: rgba(15, 20, 28, 0.78); -fx-text-fill: #e2e8f0; "
                + "-fx-background-radius: 12; -fx-padding: 5 11 5 11; -fx-font-size: 11px; -fx-cursor: hand;");
        lightingButton.setOnAction(e -> controller.toggleLightingMode());

        HBox rightBox = new HBox(8, matchCombo, standsToggleBtn, lightingButton);
        rightBox.setAlignment(Pos.CENTER_RIGHT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox topRow = new HBox(12, leftBox, spacer, rightBox);
        topRow.setAlignment(Pos.TOP_LEFT);

        standChipRow.setPickOnBounds(false);
        standChipRow.setAlignment(Pos.CENTER_RIGHT);
        standChipRow.setVisible(false);
        standChipRow.setManaged(false);

        VBox wrapper = new VBox(8, topRow, standChipRow);
        wrapper.setPickOnBounds(false);
        return wrapper;
    }

    private HBox buildBottomBar() {
        seatSummaryLabel.setStyle("-fx-text-fill: #f1f5f9; -fx-font-size: 12px; -fx-font-weight: bold;");

        priceBadgeLabel.setStyle("-fx-background-color: rgba(245, 158, 11, 0.18); -fx-text-fill: #fcd34d; "
                + "-fx-border-color: rgba(245, 158, 11, 0.7); -fx-border-radius: 10; -fx-background-radius: 10; "
                + "-fx-padding: 3 10 3 10; -fx-font-size: 13px; -fx-font-weight: bold;");

        backButton.setStyle("-fx-background-color: rgba(255,255,255,0.14); -fx-text-fill: white; "
                + "-fx-background-radius: 16; -fx-padding: 6 12 6 12; -fx-font-size: 11px; -fx-cursor: hand;");
        backButton.setOnAction(e -> controller.backToStadiumOverview());

        bookButton.setStyle("-fx-background-color: #f59e0b; -fx-text-fill: #0f172a; -fx-font-weight: bold; "
                + "-fx-background-radius: 16; -fx-padding: 6 14 6 14; -fx-font-size: 11px; -fx-cursor: hand;");
        bookButton.setOnAction(e -> onOpenBookingDialog.run());

        bottomPill.getChildren().addAll(seatSummaryLabel, priceBadgeLabel, backButton, bookButton);
        bottomPill.setAlignment(Pos.CENTER);
        bottomPill.setStyle("-fx-background-color: rgba(12, 16, 22, 0.88); -fx-background-radius: 24; "
                + "-fx-padding: 8 16 8 16; -fx-border-color: rgba(255,255,255,0.14); -fx-border-radius: 24; "
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.65), 14, 0.25, 0, 4);");

        HBox container = new HBox(bottomPill);
        container.setAlignment(Pos.BOTTOM_CENTER);
        container.setPickOnBounds(false);
        return container;
    }

    public void refreshData() {
        statusBadge.setText(controller.getModel().getConnectionStatusText());

        updatingMatches = true;
        try {
            List<MatchEvent> matches = controller.getModel().getMatches();
            matchCombo.getItems().setAll(matches);
            matchCombo.setValue(controller.getModel().getActiveMatch());
        } finally {
            updatingMatches = false;
        }

        standChipRow.getChildren().clear();
        for (StandSection stand : controller.getModel().getStands()) {
            Button chip = new Button(stand.getDisplayName() + " • ৳" + String.format("%,d", stand.getPriceBdt()));
            chip.setStyle("-fx-background-color: rgba(12, 16, 22, 0.86); -fx-text-fill: #e2e8f0; "
                    + "-fx-border-color: rgba(255,255,255,0.12); -fx-border-radius: 12; "
                    + "-fx-background-radius: 12; -fx-padding: 5 10 5 10; -fx-font-size: 11px; -fx-cursor: hand;");
            chip.setOnAction(e -> controller.focusStand(stand));
            standChipRow.getChildren().add(chip);
        }
        refreshSelection();
    }

    public void refreshSelection() {
        LightingMode lMode = controller.getModel().getLightingMode();
        lightingButton.setText(lMode == LightingMode.DAYLIGHT ? "Night Floodlights" : "Daylight");

        Seat active = controller.getModel().getSelectedSeat();
        Seat hovered = controller.getModel().getHoveredSeat();
        Seat shown = active != null ? active : hovered;

        boolean inOverview = controller.getCameraRig().getMode() == CameraMode.OVERVIEW;
        backButton.setVisible(!inOverview || active != null);
        backButton.setManaged(!inOverview || active != null);

        if (shown == null) {
            seatSummaryLabel.setText("Overview • Hover or click any seat in 3D for sightline & price");
            priceBadgeLabel.setText("৳200 – ৳2,000");
            bookButton.setDisable(true);
            bookButton.setText("Select Seat");
            return;
        }

        String statusTag = shown.getStatus() == SeatStatus.BOOKED ? " [BOOKED]" : "";
        seatSummaryLabel.setText(shown.summaryLabel() + statusTag);
        priceBadgeLabel.setText(shown.formatPriceBdt());

        boolean canBook = active != null && active.getStatus() == SeatStatus.AVAILABLE;
        bookButton.setDisable(!canBook);
        if (active == null) {
            bookButton.setText("Click to Fly In");
        } else if (active.getStatus() == SeatStatus.BOOKED) {
            bookButton.setText("Booked");
        } else {
            bookButton.setText("Book Seat (" + active.formatPriceBdt() + ")");
        }
    }
}
