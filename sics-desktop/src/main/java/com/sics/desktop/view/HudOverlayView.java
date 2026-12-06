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
 * Sleek futuristic dark-glass HUD matching the reference video:
 * clean corner typography, collapsible stand-price drawer, and contextual bottom pill
 * supporting Overview -> Block Select -> 3D Seat Sightline -> Book Seat.
 */
public final class HudOverlayView extends BorderPane {

    private final MainController controller;
    private final Label statusBadge = new Label();
    private final ComboBox<MatchEvent> matchCombo = new ComboBox<>();
    private final Button standsToggleBtn = new Button("Stands & Prices");
    private final Button lightingButton = new Button("Daylight");
    private final Button connectionButton = new Button("Database");
    private final FlowPane standChipRow = new FlowPane(8, 8);

    private final HBox bottomPill = new HBox(10);
    private final Label seatSummaryLabel = new Label("Click any stand or seat to zoom to block view");
    private final Label priceBadgeLabel = new Label("৳200 – ৳2,000");
    private final Button preview3dButton = new Button("3D Seat View");
    private final Button backToBlockButton = new Button("Back to Block");
    private final Button backOverviewButton = new Button("Overview");
    private final Button bookButton = new Button("Select Seat");

    private Runnable onOpenConnectionDialog = () -> {};
    private Runnable onOpenBookingDialog = () -> {};
    private boolean updatingMatches;
    private boolean standsExpanded = false;

    public HudOverlayView(MainController controller) {
        this.controller = controller;
        setPickOnBounds(false);
        setPadding(new Insets(18, 24, 22, 24));

        setTop(buildTopBar());
        setBottom(buildBottomBar());
    }

    public void setOnOpenConnectionDialog(Runnable handler) { this.onOpenConnectionDialog = handler; }
    public void setOnOpenBookingDialog(Runnable handler) { this.onOpenBookingDialog = handler; }

    private VBox buildTopBar() {
        Label venueTitle = new Label("SYLHET INTERNATIONAL CRICKET STADIUM");
        venueTitle.setStyle("-fx-text-fill: #F4F4F5; -fx-font-size: 13px; -fx-font-weight: bold;");

        statusBadge.setStyle("-fx-text-fill: #86EFAC; -fx-font-size: 11px;");

        connectionButton.setStyle("-fx-background-color: transparent; -fx-text-fill: #A1A1AA; "
                + "-fx-border-color: rgba(244,244,245,0.16); -fx-border-radius: 6; -fx-background-radius: 6; "
                + "-fx-padding: 2 8 2 8; -fx-font-size: 10px; -fx-cursor: hand;");
        connectionButton.setOnAction(e -> onOpenConnectionDialog.run());

        HBox leftMeta = new HBox(10, statusBadge, connectionButton);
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
        matchCombo.setStyle("-fx-background-color: rgba(13, 15, 20, 0.72); -fx-text-fill: #F4F4F5; "
                + "-fx-border-color: rgba(244,244,245,0.14); -fx-border-radius: 8; -fx-background-radius: 8; -fx-font-size: 11px;");
        matchCombo.setOnAction(e -> {
            if (!updatingMatches && matchCombo.getValue() != null) {
                controller.selectMatchAsync(matchCombo.getValue());
            }
        });

        standsToggleBtn.setStyle("-fx-background-color: rgba(234, 179, 8, 0.14); -fx-text-fill: #F6BE4F; "
                + "-fx-border-color: rgba(234, 179, 8, 0.45); -fx-border-radius: 8; -fx-background-radius: 8; "
                + "-fx-padding: 5 12 5 12; -fx-font-size: 11px; -fx-font-weight: bold; -fx-cursor: hand;");
        standsToggleBtn.setOnAction(e -> {
            standsExpanded = !standsExpanded;
            standChipRow.setVisible(standsExpanded);
            standChipRow.setManaged(standsExpanded);
        });

        lightingButton.setStyle("-fx-background-color: rgba(13, 15, 20, 0.72); -fx-text-fill: #E4E4E7; "
                + "-fx-border-color: rgba(244,244,245,0.14); -fx-border-radius: 8; -fx-background-radius: 8; "
                + "-fx-padding: 5 12 5 12; -fx-font-size: 11px; -fx-cursor: hand;");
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

        VBox wrapper = new VBox(10, topRow, standChipRow);
        wrapper.setPickOnBounds(false);
        return wrapper;
    }

    private HBox buildBottomBar() {
        seatSummaryLabel.setStyle("-fx-text-fill: #F4F4F5; -fx-font-size: 12px; -fx-font-weight: bold;");

        priceBadgeLabel.setStyle("-fx-background-color: rgba(234, 179, 8, 0.14); -fx-text-fill: #F6BE4F; "
                + "-fx-border-color: rgba(234, 179, 8, 0.50); -fx-border-radius: 8; -fx-background-radius: 8; "
                + "-fx-padding: 4 10 4 10; -fx-font-size: 12px; -fx-font-weight: bold;");

        String ghostBtnStyle = "-fx-background-color: rgba(255,255,255,0.10); -fx-text-fill: #F4F4F5; "
                + "-fx-border-color: rgba(255,255,255,0.14); -fx-border-radius: 14; -fx-background-radius: 14; "
                + "-fx-padding: 6 12 6 12; -fx-font-size: 11px; -fx-cursor: hand;";

        preview3dButton.setStyle(ghostBtnStyle);
        preview3dButton.setOnAction(e -> controller.previewSelectedSeatIn3D());

        backToBlockButton.setStyle(ghostBtnStyle);
        backToBlockButton.setOnAction(e -> controller.backToBlockSelection());

        backOverviewButton.setStyle(ghostBtnStyle);
        backOverviewButton.setOnAction(e -> controller.backToStadiumOverview());

        bookButton.setStyle("-fx-background-color: #EAB308; -fx-text-fill: #090A0D; -fx-font-weight: bold; "
                + "-fx-background-radius: 14; -fx-padding: 6 14 6 14; -fx-font-size: 11px; -fx-cursor: hand;");
        bookButton.setOnAction(e -> onOpenBookingDialog.run());

        bottomPill.getChildren().addAll(
                seatSummaryLabel, priceBadgeLabel, preview3dButton, backToBlockButton, backOverviewButton, bookButton);
        bottomPill.setAlignment(Pos.CENTER);
        bottomPill.setStyle("-fx-background-color: rgba(11, 13, 18, 0.88); -fx-background-radius: 22; "
                + "-fx-padding: 8 16 8 16; -fx-border-color: rgba(244,244,245,0.13); -fx-border-radius: 22;");

        HBox container = new HBox(bottomPill);
        container.setAlignment(Pos.BOTTOM_CENTER);
        container.setPickOnBounds(false);
        return container;
    }

    public void refreshData() {
        statusBadge.setText("● " + controller.getModel().getConnectionStatusText());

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
            Button chip = new Button(stand.getDisplayName() + "  •  ৳" + String.format("%,d", stand.getPriceBdt()));
            chip.setStyle("-fx-background-color: rgba(13, 15, 20, 0.88); -fx-text-fill: #E4E4E7; "
                    + "-fx-border-color: rgba(244,244,245,0.14); -fx-border-radius: 8; "
                    + "-fx-background-radius: 8; -fx-padding: 6 10 6 10; -fx-font-size: 11px; -fx-cursor: hand;");
            chip.setOnAction(e -> {
                standsExpanded = false;
                standChipRow.setVisible(false);
                standChipRow.setManaged(false);
                controller.focusStand(stand);
            });
            standChipRow.getChildren().add(chip);
        }
        refreshSelection();
    }

    public void refreshSelection() {
        LightingMode lMode = controller.getModel().getLightingMode();
        lightingButton.setText(lMode == LightingMode.DAYLIGHT ? "Floodlit Night" : "Daylight");

        Seat active = controller.getModel().getSelectedSeat();
        Seat hovered = controller.getModel().getHoveredSeat();
        Seat shown = active != null ? active : hovered;

        CameraMode camMode = controller.getCameraRig().getMode();
        boolean inOverview = camMode == CameraMode.OVERVIEW;
        boolean inBlock = camMode == CameraMode.BLOCK_SELECT || camMode == CameraMode.FLY_TO_BLOCK;
        boolean inFirstPerson = camMode == CameraMode.SEAT_FIRST_PERSON
                || camMode == CameraMode.FLY_TO_ROW || camMode == CameraMode.TURN_TO_PITCH;

        setVisibleManaged(preview3dButton, active != null && !inFirstPerson);
        setVisibleManaged(backToBlockButton, inFirstPerson);
        setVisibleManaged(backOverviewButton, !inOverview);

        if (shown == null) {
            seatSummaryLabel.setText(inBlock
                    ? "Block View • Click any seat to select, click again for 3D sightline"
                    : "Overview • Click any stand or seat to zoom into block view");
            priceBadgeLabel.setText("৳200 – ৳2,000");
            bookButton.setDisable(true);
            bookButton.setText("Select Seat");
            return;
        }

        String statusTag = shown.getStatus() == SeatStatus.BOOKED ? " (Booked)" : "";
        seatSummaryLabel.setText(shown.summaryLabel() + statusTag);
        priceBadgeLabel.setText(shown.formatPriceBdt());

        boolean canBook = active != null && active.getStatus() == SeatStatus.AVAILABLE;
        bookButton.setDisable(!canBook);
        if (active == null) {
            bookButton.setText("Select Seat");
        } else if (active.getStatus() == SeatStatus.BOOKED) {
            bookButton.setText("Booked");
        } else {
            bookButton.setText("Book Seat (" + active.formatPriceBdt() + ")");
        }
    }

    private static void setVisibleManaged(Button btn, boolean show) {
        btn.setVisible(show);
        btn.setManaged(show);
    }
}
