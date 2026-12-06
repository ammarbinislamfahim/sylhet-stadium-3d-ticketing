package com.sics.desktop.view;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandSection;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.SeatIntelligenceEngine;
import com.sics.desktop.controller.MainController;
import com.sics.desktop.model.DataSourceMode;
import com.sics.desktop.model.LightingMode;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;

/**
 * Clean, architectural 2D HUD overlay styled via sics-ui.css:
 * - Unobstructed 3D viewport with crisp top typography and zero leaked raw errors
 * - Collapsible right-side Stands & Pricing schedule drawer
 * - Structured bottom floating dock with two-line seat readout, tabular BDT price, and contextual actions
 */
public final class HudOverlayView extends BorderPane {

    private final MainController controller;
    private final Label statusBadge = new Label("Offline Demo");
    private final ComboBox<MatchEvent> matchCombo = new ComboBox<>();
    private final MenuButton smartPickBtn = new MenuButton("Smart Pick");
    private final Button standsToggleBtn = new Button("Stands & Prices");
    private final Button lightingButton = new Button("Daylight");
    private final Button connectionButton = new Button("Database");

    private final VBox standsDrawer = new VBox(8);
    private final VBox standsListBox = new VBox(6);

    private final HBox bottomDock = new HBox(14);
    private final Label seatTitleLabel = new Label("Sylhet International Cricket Stadium");
    private final Label seatSubLabel = new Label("Click any stand or seat to zoom into block view");
    private final Label priceBadgeLabel = new Label("৳ 200 – 2,000");
    private final Button ballSimButton = new Button("6-Hit Sim");
    private final Button preview3dButton = new Button("3D Sightline");
    private final Button backToBlockButton = new Button("Back to Block");
    private final Button backOverviewButton = new Button("Overview");
    private final Button bookButton = new Button("Reserve Seat");

    private Runnable onOpenConnectionDialog = () -> {};
    private Runnable onOpenBookingDialog = () -> {};
    private boolean updatingMatches;
    private boolean drawerOpen = false;

    public HudOverlayView(MainController controller) {
        this.controller = controller;
        setPickOnBounds(false);
        setPadding(new Insets(20, 24, 24, 24));

        setTop(buildTopBar());
        setRight(buildStandsDrawer());
        setBottom(buildBottomDock());
    }

    public void setOnOpenConnectionDialog(Runnable handler) { this.onOpenConnectionDialog = handler; }
    public void setOnOpenBookingDialog(Runnable handler) { this.onOpenBookingDialog = handler; }

    private HBox buildTopBar() {
        Label venueTitle = new Label("SYLHET INTERNATIONAL CRICKET STADIUM");
        venueTitle.getStyleClass().add("sics-venue-title");

        Label venueSub = new Label("Lakatura, Sylhet  ·  Interactive 3D Ticketing");
        venueSub.getStyleClass().add("sics-venue-sub");

        statusBadge.getStyleClass().add("sics-status-chip");
        connectionButton.getStyleClass().add("sics-ghost-btn");
        connectionButton.setOnAction(e -> onOpenConnectionDialog.run());

        HBox statusRow = new HBox(8, statusBadge, connectionButton);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        VBox titleVBox = new VBox(3, venueTitle, venueSub, statusRow);

        HBox leftBox = new HBox(10);
        leftBox.setAlignment(Pos.CENTER_LEFT);
        var iconStream = HudOverlayView.class.getResourceAsStream("/icons/sics-icon.png");
        if (iconStream != null) {
            javafx.scene.image.ImageView logoView = new javafx.scene.image.ImageView(new javafx.scene.image.Image(iconStream));
            logoView.setFitWidth(42);
            logoView.setFitHeight(42);
            logoView.setPreserveRatio(true);
            logoView.setSmooth(true);
            leftBox.getChildren().add(logoView);
        }
        leftBox.getChildren().add(titleVBox);
        leftBox.getStyleClass().add("sics-brand-pill");

        matchCombo.getStyleClass().add("sics-match-combo");
        matchCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(MatchEvent m) {
                return m == null ? "" : m.getTitle();
            }
            @Override
            public MatchEvent fromString(String s) { return null; }
        });
        matchCombo.setOnAction(e -> {
            if (!updatingMatches && matchCombo.getValue() != null) {
                controller.selectMatchAsync(matchCombo.getValue());
            }
        });

        MenuItem bestAll = new MenuItem("Best Overall Sightline");
        bestAll.setOnAction(e -> { setDrawerOpen(false); controller.recommendAndFocusBestSeat(0); });
        MenuItem bestMid = new MenuItem("Best Value  (≤ ৳ 600)");
        bestMid.setOnAction(e -> { setDrawerOpen(false); controller.recommendAndFocusBestSeat(600); });
        MenuItem bestBudget = new MenuItem("Budget Best  (≤ ৳ 300)");
        bestBudget.setOnAction(e -> { setDrawerOpen(false); controller.recommendAndFocusBestSeat(300); });
        smartPickBtn.getItems().setAll(bestAll, bestMid, bestBudget);
        smartPickBtn.getStyleClass().add("sics-smart-btn");

        standsToggleBtn.getStyleClass().add("sics-accent-ghost-btn");
        standsToggleBtn.setOnAction(e -> setDrawerOpen(!drawerOpen));

        lightingButton.getStyleClass().add("sics-ghost-btn");
        lightingButton.setOnAction(e -> controller.toggleLightingMode());

        HBox rightBox = new HBox(8, matchCombo, smartPickBtn, standsToggleBtn, lightingButton);
        rightBox.setAlignment(Pos.CENTER_RIGHT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox topRow = new HBox(16, leftBox, spacer, rightBox);
        topRow.setAlignment(Pos.TOP_LEFT);
        topRow.setPickOnBounds(false);
        return topRow;
    }

    private VBox buildStandsDrawer() {
        Label header = new Label("Stands & Ticket Pricing");
        header.getStyleClass().add("sics-drawer-title");

        ScrollPane scroll = new ScrollPane(standsListBox);
        scroll.getStyleClass().add("sics-scroll-clean");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMaxHeight(420);

        standsDrawer.getChildren().addAll(header, scroll);
        standsDrawer.getStyleClass().add("sics-drawer");
        standsDrawer.setPrefWidth(368);
        standsDrawer.setMaxWidth(368);
        standsDrawer.setMaxHeight(490);
        BorderPane.setMargin(standsDrawer, new Insets(12, 0, 12, 0));
        BorderPane.setAlignment(standsDrawer, Pos.TOP_RIGHT);
        setDrawerOpen(false);
        return standsDrawer;
    }

    private HBox buildBottomDock() {
        seatTitleLabel.getStyleClass().add("sics-dock-title");
        seatSubLabel.getStyleClass().add("sics-dock-sub");
        VBox seatText = new VBox(2, seatTitleLabel, seatSubLabel);
        seatText.setAlignment(Pos.CENTER_LEFT);

        Region divider1 = new Region();
        divider1.getStyleClass().add("sics-divider");

        priceBadgeLabel.getStyleClass().add("sics-dock-price");

        Region divider2 = new Region();
        divider2.getStyleClass().add("sics-divider");

        ballSimButton.getStyleClass().add("sics-smart-btn");
        ballSimButton.setOnAction(e -> controller.toggleBallSim());

        preview3dButton.getStyleClass().add("sics-ghost-btn");
        preview3dButton.setOnAction(e -> controller.previewSelectedSeatIn3D());

        backToBlockButton.getStyleClass().add("sics-ghost-btn");
        backToBlockButton.setOnAction(e -> controller.backToBlockSelection());

        backOverviewButton.getStyleClass().add("sics-ghost-btn");
        backOverviewButton.setOnAction(e -> controller.backToStadiumOverview());

        bookButton.getStyleClass().add("sics-primary-cta");
        bookButton.setOnAction(e -> onOpenBookingDialog.run());

        bottomDock.getChildren().addAll(
                seatText, divider1, priceBadgeLabel, divider2,
                ballSimButton, preview3dButton, backToBlockButton, backOverviewButton, bookButton);
        bottomDock.setAlignment(Pos.CENTER);
        bottomDock.getStyleClass().add("sics-bottom-dock");

        HBox container = new HBox(bottomDock);
        container.setAlignment(Pos.BOTTOM_CENTER);
        container.setPickOnBounds(false);
        return container;
    }

    private void setDrawerOpen(boolean open) {
        this.drawerOpen = open;
        standsDrawer.setVisible(open);
        standsDrawer.setManaged(open);
    }

    public void refreshData() {
        statusBadge.setText(controller.getModel().getConnectionStatusText());
        statusBadge.getStyleClass().remove("sics-status-chip-ok");
        if (controller.getModel().getActiveMode() != DataSourceMode.OFFLINE_DEMO) {
            statusBadge.getStyleClass().add("sics-status-chip-ok");
        }

        updatingMatches = true;
        try {
            List<MatchEvent> matches = controller.getModel().getMatches();
            matchCombo.getItems().setAll(matches);
            matchCombo.setValue(controller.getModel().getActiveMatch());
        } finally {
            updatingMatches = false;
        }

        standsListBox.getChildren().clear();
        for (StandSection stand : controller.getModel().getStands()) {
            Label name = new Label(stand.getDisplayName());
            name.getStyleClass().add("sics-stand-name");
            name.setMinWidth(0);
            Label meta = new Label(stand.getCompassSide() + "  ·  " + stand.getAvailableSeats() + " available");
            meta.getStyleClass().add("sics-stand-meta");
            VBox left = new VBox(2, name, meta);
            HBox.setHgrow(left, Priority.ALWAYS);

            Label price = new Label("৳ " + String.format("%,d", stand.getPriceBdt()));
            price.getStyleClass().add("sics-stand-price");
            price.setMinWidth(Region.USE_PREF_SIZE);

            HBox row = new HBox(10, left, price);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("sics-stand-row");
            row.setOnMouseClicked(e -> {
                setDrawerOpen(false);
                controller.focusStand(stand);
            });
            standsListBox.getChildren().add(row);
        }
        refreshSelection();
    }

    public void refreshSelection() {
        LightingMode lMode = controller.getModel().getLightingMode();
        lightingButton.setText(lMode == LightingMode.DAYLIGHT ? "Night Mode" : "Daylight");

        boolean ballActive = controller.isBallSimActive();
        ballSimButton.setText(ballActive ? "Stop 6-Hit Sim" : "6-Hit Sim");
        ballSimButton.getStyleClass().remove("sics-smart-btn-active");
        if (ballActive) {
            ballSimButton.getStyleClass().add("sics-smart-btn-active");
        }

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
            seatTitleLabel.setText(inBlock ? "Block Selection" : "Stadium Overview");
            seatSubLabel.setText(inBlock
                    ? "Hover or click a seat to select  ·  Click again for 3D sightline"
                    : "Click any stand to zoom into block view  ·  Or try Smart Pick");
            priceBadgeLabel.setText("৳ 200 – 2,000");
            bookButton.setDisable(true);
            bookButton.setText("Reserve Seat");
            return;
        }

        String availability = shown.getStatus() == SeatStatus.BOOKED ? "Booked" : "Available";
        SeatIntelligenceEngine.SeatReport report = controller.analyzeSeat(shown);
        String intelText = report != null ? ("  ·  " + report.compactSummary()) : "";
        seatTitleLabel.setText(shown.getStandName());
        seatSubLabel.setText("Block " + shown.getBlockLabel() + "  ·  Row " + shown.getRowLabel()
                + "  ·  Seat " + shown.getSeatNumber() + "  ·  " + availability + intelText);
        priceBadgeLabel.setText("৳ " + String.format("%,d", shown.getPriceBdt()));

        boolean canBook = active != null && active.getStatus() == SeatStatus.AVAILABLE;
        bookButton.setDisable(!canBook);
        bookButton.setText(active != null && active.getStatus() == SeatStatus.BOOKED ? "Booked" : "Reserve Seat");
    }

    private static void setVisibleManaged(Button btn, boolean show) {
        btn.setVisible(show);
        btn.setManaged(show);
    }
}
