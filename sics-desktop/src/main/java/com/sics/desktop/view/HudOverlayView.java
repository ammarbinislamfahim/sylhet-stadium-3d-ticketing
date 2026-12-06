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
 * Floating 2D HUD layered over the 3D stadium viewport showing corner branding,
 * match selector, stand price chips, and the bottom floating seat-price & action pill.
 */
public final class HudOverlayView extends BorderPane {

    private final MainController controller;
    private final Label statusBadge = new Label();
    private final ComboBox<MatchEvent> matchCombo = new ComboBox<>();
    private final Button lightingButton = new Button("Night Floodlights");
    private final Button connectionButton = new Button("DB / Server");
    private final FlowPane standChipRow = new FlowPane(6, 6);

    private final HBox bottomPill = new HBox(14);
    private final Label seatSummaryLabel = new Label("Click any stand or seat in 3D to inspect sightline & ticket price");
    private final Label priceBadgeLabel = new Label("৳ —");
    private final Button backButton = new Button("Back to Stadium");
    private final Button bookButton = new Button("Select Seat");

    private Runnable onOpenConnectionDialog = () -> {};
    private Runnable onOpenBookingDialog = () -> {};
    private boolean updatingMatches;

    public HudOverlayView(MainController controller) {
        this.controller = controller;
        setPickOnBounds(false);
        setPadding(new Insets(16, 20, 20, 20));

        setTop(buildTopBar());
        setBottom(buildBottomBar());
    }

    public void setOnOpenConnectionDialog(Runnable handler) { this.onOpenConnectionDialog = handler; }
    public void setOnOpenBookingDialog(Runnable handler) { this.onOpenBookingDialog = handler; }

    private VBox buildTopBar() {
        Label venueTitle = new Label("SYLHET INTERNATIONAL CRICKET STADIUM");
        venueTitle.setStyle("-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold; "
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.75), 6, 0.3, 0, 1);");

        statusBadge.setStyle("-fx-background-color: rgba(16, 24, 32, 0.78); -fx-text-fill: #86efac; "
                + "-fx-padding: 4 10 4 10; -fx-background-radius: 12; -fx-font-size: 11px;");

        connectionButton.setStyle("-fx-background-color: rgba(255,255,255,0.16); -fx-text-fill: white; "
                + "-fx-background-radius: 12; -fx-font-size: 11px; -fx-cursor: hand;");
        connectionButton.setOnAction(e -> onOpenConnectionDialog.run());

        HBox leftMeta = new HBox(8, statusBadge, connectionButton);
        leftMeta.setAlignment(Pos.CENTER_LEFT);
        VBox leftBox = new VBox(5, venueTitle, leftMeta);

        matchCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(MatchEvent m) {
                return m == null ? "" : m.getTitle();
            }
            @Override
            public MatchEvent fromString(String s) { return null; }
        });
        matchCombo.setStyle("-fx-background-color: rgba(16, 24, 32, 0.84); -fx-text-fill: white; -fx-font-size: 12px;");
        matchCombo.setOnAction(e -> {
            if (!updatingMatches && matchCombo.getValue() != null) {
                controller.selectMatchAsync(matchCombo.getValue());
            }
        });

        lightingButton.setStyle("-fx-background-color: rgba(16, 24, 32, 0.84); -fx-text-fill: #fde68a; "
                + "-fx-background-radius: 14; -fx-padding: 6 12 6 12; -fx-font-size: 11px; -fx-cursor: hand;");
        lightingButton.setOnAction(e -> controller.toggleLightingMode());

        HBox rightBox = new HBox(8, matchCombo, lightingButton);
        rightBox.setAlignment(Pos.CENTER_RIGHT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox topRow = new HBox(12, leftBox, spacer, rightBox);
        topRow.setAlignment(Pos.TOP_LEFT);

        standChipRow.setPickOnBounds(false);
        standChipRow.setAlignment(Pos.CENTER_LEFT);

        VBox wrapper = new VBox(8, topRow, standChipRow);
        wrapper.setPickOnBounds(false);
        return wrapper;
    }

    private HBox buildBottomBar() {
        seatSummaryLabel.setStyle("-fx-text-fill: #f3f4f6; -fx-font-size: 13px; -fx-font-weight: bold;");

        priceBadgeLabel.setStyle("-fx-background-color: rgba(245, 158, 11, 0.22); -fx-text-fill: #fcd34d; "
                + "-fx-border-color: #f59e0b; -fx-border-radius: 10; -fx-background-radius: 10; "
                + "-fx-padding: 4 10 4 10; -fx-font-size: 14px; -fx-font-weight: bold;");

        backButton.setStyle("-fx-background-color: rgba(255,255,255,0.14); -fx-text-fill: white; "
                + "-fx-background-radius: 18; -fx-padding: 8 14 8 14; -fx-font-size: 12px; -fx-cursor: hand;");
        backButton.setOnAction(e -> controller.backToStadiumOverview());

        bookButton.setStyle("-fx-background-color: #f59e0b; -fx-text-fill: #111827; -fx-font-weight: bold; "
                + "-fx-background-radius: 18; -fx-padding: 8 16 8 16; -fx-font-size: 12px; -fx-cursor: hand;");
        bookButton.setOnAction(e -> onOpenBookingDialog.run());

        bottomPill.getChildren().addAll(seatSummaryLabel, priceBadgeLabel, backButton, bookButton);
        bottomPill.setAlignment(Pos.CENTER);
        bottomPill.setStyle("-fx-background-color: rgba(15, 23, 32, 0.88); -fx-background-radius: 26; "
                + "-fx-padding: 10 18 10 18; -fx-border-color: rgba(255,255,255,0.16); -fx-border-radius: 26;");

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
            chip.setStyle("-fx-background-color: rgba(15, 23, 32, 0.78); -fx-text-fill: #e5e7eb; "
                    + "-fx-background-radius: 12; -fx-padding: 4 10 4 10; -fx-font-size: 11px; -fx-cursor: hand;");
            chip.setOnAction(e -> controller.focusStand(stand));
            standChipRow.getChildren().add(chip);
        }
        refreshSelection();
    }

    public void refreshSelection() {
        LightingMode lMode = controller.getModel().getLightingMode();
        lightingButton.setText(lMode == LightingMode.DAYLIGHT ? "Switch to Floodlit Night" : "Switch to Daylight");

        Seat active = controller.getModel().getSelectedSeat();
        Seat hovered = controller.getModel().getHoveredSeat();
        Seat shown = active != null ? active : hovered;

        boolean inOverview = controller.getCameraRig().getMode() == CameraMode.OVERVIEW;
        backButton.setVisible(!inOverview || active != null);
        backButton.setManaged(!inOverview || active != null);

        if (shown == null) {
            seatSummaryLabel.setText("Overview • Hover or click any stand/seat to view 3D sightline & BDT price");
            priceBadgeLabel.setText("৳200 – ৳2,000");
            bookButton.setDisable(true);
            bookButton.setText("Select a Seat");
            return;
        }

        String statusTag = shown.getStatus() == SeatStatus.BOOKED ? " [BOOKED]" : " [AVAILABLE]";
        seatSummaryLabel.setText(shown.summaryLabel() + statusTag);
        priceBadgeLabel.setText(shown.formatPriceBdt());

        boolean canBook = active != null && active.getStatus() == SeatStatus.AVAILABLE;
        bookButton.setDisable(!canBook);
        if (active == null) {
            bookButton.setText("Click to Preview 3D");
        } else if (active.getStatus() == SeatStatus.BOOKED) {
            bookButton.setText("Already Booked");
        } else {
            bookButton.setText("Book Seat (" + active.formatPriceBdt() + ")");
        }
    }
}
