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
 * Quiet obsidian-graphite HUD overlay following unslop & ui-ux-pro-max rules:
 * 4px spacing grid, single championship gold accent, high-contrast tabular numbers,
 * and unobstructed 3D stadium viewport.
 */
public final class HudOverlayView extends BorderPane {

    private final MainController controller;
    private final Label statusBadge = new Label();
    private final ComboBox<MatchEvent> matchCombo = new ComboBox<>();
    private final Button standsToggleBtn = new Button("Stands & prices");
    private final Button lightingButton = new Button("Daylight");
    private final Button connectionButton = new Button("Database");
    private final FlowPane standChipRow = new FlowPane(8, 8);

    private final HBox bottomPill = new HBox(12);
    private final Label seatSummaryLabel = new Label("Hover or click any seat to inspect sightline and price");
    private final Label priceBadgeLabel = new Label("৳200 – ৳2,000");
    private final Button backButton = new Button("Overview");
    private final Button bookButton = new Button("Select seat");

    private Runnable onOpenConnectionDialog = () -> {};
    private Runnable onOpenBookingDialog = () -> {};
    private boolean updatingMatches;
    private boolean standsExpanded = false;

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
        Label venueTitle = new Label("Sylhet International Cricket Stadium");
        venueTitle.setStyle("-fx-text-fill: " + ThemeTokens.TEXT_PRIMARY + "; -fx-font-size: 14px; -fx-font-weight: bold;");

        statusBadge.setStyle("-fx-background-color: " + ThemeTokens.HUD_SURFACE + "; -fx-text-fill: " + ThemeTokens.STATUS_OK + "; "
                + "-fx-border-color: " + ThemeTokens.HUD_BORDER + "; -fx-border-radius: 8; -fx-background-radius: 8; "
                + "-fx-padding: 4 8 4 8; -fx-font-size: 11px;");

        connectionButton.setStyle("-fx-background-color: " + ThemeTokens.HUD_SURFACE_RAISED + "; -fx-text-fill: " + ThemeTokens.TEXT_SECONDARY + "; "
                + "-fx-border-color: " + ThemeTokens.HUD_BORDER + "; -fx-border-radius: 8; -fx-background-radius: 8; "
                + "-fx-padding: 4 10 4 10; -fx-font-size: 11px; -fx-cursor: hand;");
        connectionButton.setOnAction(e -> onOpenConnectionDialog.run());

        HBox leftMeta = new HBox(8, statusBadge, connectionButton);
        leftMeta.setAlignment(Pos.CENTER_LEFT);
        VBox leftBox = new VBox(4, venueTitle, leftMeta);

        matchCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(MatchEvent m) {
                return m == null ? "" : m.getTitle();
            }
            @Override
            public MatchEvent fromString(String s) { return null; }
        });
        matchCombo.setStyle("-fx-background-color: " + ThemeTokens.HUD_SURFACE + "; -fx-text-fill: " + ThemeTokens.TEXT_PRIMARY + "; "
                + "-fx-border-color: " + ThemeTokens.HUD_BORDER + "; -fx-border-radius: 10; -fx-background-radius: 10; -fx-font-size: 12px;");
        matchCombo.setOnAction(e -> {
            if (!updatingMatches && matchCombo.getValue() != null) {
                controller.selectMatchAsync(matchCombo.getValue());
            }
        });

        standsToggleBtn.setStyle("-fx-background-color: " + ThemeTokens.ACCENT_GOLD_BG + "; -fx-text-fill: " + ThemeTokens.ACCENT_GOLD + "; "
                + "-fx-border-color: " + ThemeTokens.ACCENT_GOLD_BORDER + "; -fx-border-radius: 10; -fx-background-radius: 10; "
                + "-fx-padding: 6 12 6 12; -fx-font-size: 12px; -fx-font-weight: bold; -fx-cursor: hand;");
        standsToggleBtn.setOnAction(e -> {
            standsExpanded = !standsExpanded;
            standChipRow.setVisible(standsExpanded);
            standChipRow.setManaged(standsExpanded);
        });

        lightingButton.setStyle("-fx-background-color: " + ThemeTokens.HUD_SURFACE + "; -fx-text-fill: " + ThemeTokens.TEXT_PRIMARY + "; "
                + "-fx-border-color: " + ThemeTokens.HUD_BORDER + "; -fx-border-radius: 10; -fx-background-radius: 10; "
                + "-fx-padding: 6 12 6 12; -fx-font-size: 12px; -fx-cursor: hand;");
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
        seatSummaryLabel.setStyle("-fx-text-fill: " + ThemeTokens.TEXT_PRIMARY + "; -fx-font-size: 12px; -fx-font-weight: bold;");

        priceBadgeLabel.setStyle("-fx-background-color: " + ThemeTokens.ACCENT_GOLD_BG + "; -fx-text-fill: " + ThemeTokens.ACCENT_GOLD + "; "
                + "-fx-border-color: " + ThemeTokens.ACCENT_GOLD_BORDER + "; -fx-border-radius: 8; -fx-background-radius: 8; "
                + "-fx-padding: 4 10 4 10; -fx-font-size: 13px; -fx-font-weight: bold;");

        backButton.setStyle("-fx-background-color: " + ThemeTokens.HUD_SURFACE_RAISED + "; -fx-text-fill: " + ThemeTokens.TEXT_PRIMARY + "; "
                + "-fx-border-color: " + ThemeTokens.HUD_BORDER + "; -fx-border-radius: 14; -fx-background-radius: 14; "
                + "-fx-padding: 6 12 6 12; -fx-font-size: 12px; -fx-cursor: hand;");
        backButton.setOnAction(e -> controller.backToStadiumOverview());

        bookButton.setStyle("-fx-background-color: " + ThemeTokens.ACCENT_GOLD + "; -fx-text-fill: #090A0D; -fx-font-weight: bold; "
                + "-fx-background-radius: 14; -fx-padding: 6 14 6 14; -fx-font-size: 12px; -fx-cursor: hand;");
        bookButton.setOnAction(e -> onOpenBookingDialog.run());

        bottomPill.getChildren().addAll(seatSummaryLabel, priceBadgeLabel, backButton, bookButton);
        bottomPill.setAlignment(Pos.CENTER);
        bottomPill.setStyle("-fx-background-color: " + ThemeTokens.HUD_SURFACE + "; -fx-background-radius: 22; "
                + "-fx-padding: 8 16 8 16; -fx-border-color: " + ThemeTokens.HUD_BORDER + "; -fx-border-radius: 22;");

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
            chip.setStyle("-fx-background-color: " + ThemeTokens.HUD_SURFACE + "; -fx-text-fill: " + ThemeTokens.TEXT_PRIMARY + "; "
                    + "-fx-border-color: " + ThemeTokens.HUD_BORDER + "; -fx-border-radius: 10; "
                    + "-fx-background-radius: 10; -fx-padding: 6 10 6 10; -fx-font-size: 11px; -fx-cursor: hand;");
            chip.setOnAction(e -> controller.focusStand(stand));
            standChipRow.getChildren().add(chip);
        }
        refreshSelection();
    }

    public void refreshSelection() {
        LightingMode lMode = controller.getModel().getLightingMode();
        lightingButton.setText(lMode == LightingMode.DAYLIGHT ? "Floodlit night" : "Daylight");

        Seat active = controller.getModel().getSelectedSeat();
        Seat hovered = controller.getModel().getHoveredSeat();
        Seat shown = active != null ? active : hovered;

        boolean inOverview = controller.getCameraRig().getMode() == CameraMode.OVERVIEW;
        backButton.setVisible(!inOverview || active != null);
        backButton.setManaged(!inOverview || active != null);

        if (shown == null) {
            seatSummaryLabel.setText("Overview • Hover or click any seat for 3D sightline and price");
            priceBadgeLabel.setText("৳200 – ৳2,000");
            bookButton.setDisable(true);
            bookButton.setText("Select seat");
            return;
        }

        String statusTag = shown.getStatus() == SeatStatus.BOOKED ? " (Booked)" : "";
        seatSummaryLabel.setText(shown.summaryLabel() + statusTag);
        priceBadgeLabel.setText(shown.formatPriceBdt());

        boolean canBook = active != null && active.getStatus() == SeatStatus.AVAILABLE;
        bookButton.setDisable(!canBook);
        if (active == null) {
            bookButton.setText("Click to inspect");
        } else if (active.getStatus() == SeatStatus.BOOKED) {
            bookButton.setText("Booked");
        } else {
            bookButton.setText("Book seat (" + active.formatPriceBdt() + ")");
        }
    }
}
