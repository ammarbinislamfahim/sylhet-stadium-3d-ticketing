package com.sics.desktop.view;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.StadiumCamera;
import com.sics.core.stadium.StadiumShot;
import com.sics.core.stadium.ViewScale;
import com.sics.core.text.DisplayText;
import com.sics.desktop.controller.MainController;
import com.sics.desktop.model.LightingMode;
import com.sics.server.db.DatabaseConfig;
import javafx.animation.AnimationTimer;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** The window: the ground from edge to edge, and lying on it only what is needed where the person is. */
public final class MainWindowView extends StackPane {

    private static final double EDGE = 22.0;
    private static final double SHELF_ROOM = 178.0;
    private static final PseudoClass LIVE = PseudoClass.getPseudoClass("live");

    private final MainController controller;
    private final StadiumCamera camera;
    private final StadiumPictureView picture;
    private final PricePlatesLayer plates;
    private final StandShelf shelf;
    private final SeatTiles tiles;
    private final SeatDock dock;
    private final Sheet sheet;
    private final Label over = Parts.label("", "headline-over");
    private final Label headline = Parts.label("", "headline");
    private final Button back;
    private final HBox titles;
    private final Label seatTag = Parts.label("", "seat-tag");
    private final Segments fixtures = new Segments();
    private final ToggleButton day;
    private final ToggleButton lights;
    private final ToggleButton six = new ToggleButton("Watch a six");
    private final Button source = new Button();
    private final Node header;
    private final AnimationTimer frameTimer;
    private String drawn = "";
    private int dataVersion;
    private long lastNanos;

    public MainWindowView(MainController controller, DatabaseConfig config) {
        this.controller = controller;
        this.camera = controller.getCamera();
        PictureStore pictures = new PictureStore();
        this.picture = new StadiumPictureView(controller, pictures);
        this.plates = new PricePlatesLayer(controller, p -> picture.project(p.getX(), p.getY(), p.getZ()));
        this.shelf = new StandShelf(controller, picture);
        this.tiles = new SeatTiles(controller, picture);
        this.sheet = new Sheet(controller, picture, config);
        this.dock = new SeatDock(controller, picture, sheet::openBooking);
        getStyleClass().addAll("window", "by-day");

        Region shade = new Region();
        shade.getStyleClass().add("shade");
        shade.setMouseTransparent(true);
        shade.setPrefHeight(270);
        shade.setMaxHeight(USE_PREF_SIZE);
        StackPane.setAlignment(shade, Pos.TOP_CENTER);

        Segments light = new Segments();
        day = light.add("", Parts.icon(Parts.SUN), false, () -> controller.setLighting(LightingMode.DAYLIGHT));
        lights = light.add("", Parts.icon(Parts.LAMPS), true, () -> controller.setLighting(LightingMode.FLOODLIT_NIGHT));
        named(day, "By day");
        named(lights, "Under floodlights");
        header = buildHeader(light);
        StackPane.setAlignment(header, Pos.TOP_CENTER);

        back = Parts.round(Parts.BACK, "Back", this::goBack);
        back.getStyleClass().add("round-large");
        titles = new HBox(16, back, new VBox(over, headline));
        titles.setAlignment(Pos.CENTER_LEFT);
        titles.setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        titles.setPickOnBounds(false);
        StackPane.setAlignment(titles, Pos.TOP_LEFT);
        StackPane.setMargin(titles, new Insets(86, EDGE, 0, EDGE));

        StackPane.setAlignment(shelf, Pos.BOTTOM_CENTER);
        StackPane.setAlignment(tiles, Pos.TOP_RIGHT);
        StackPane.setMargin(tiles, new Insets(84, EDGE, EDGE, 0));
        StackPane.setAlignment(dock, Pos.BOTTOM_LEFT);

        getChildren().addAll(picture, shade, plates, titles, shelf, tiles, dock, buildTagLayer(), header, sheet);

        plates.setOnHover(code -> {
            picture.lightUp(code);
            shelf.lift(code);
        });
        picture.setOnStandHover(code -> {
            plates.highlight(code);
            shelf.lift(code);
            if (code != null) shelf.reveal(code);
        });
        shelf.setOnHover(code -> {
            plates.highlight(code);
            picture.lightUp(code);
        });
        shelf.setOnBudget(plates::setBudget);
        sheet.setOnChanged(this::redraw);
        sheet.setOnTaken(tiles::setNotice);
        sheet.setOnBooked(this::seatsChanged);

        controller.setOnDataChanged(() -> {
            MatchEvent now = controller.getModel().getActiveMatch();
            picture.setRedBall(now != null && DisplayText.isRedBall(now.getFormat()));
            seatsChanged();
            showFixtures();
            showSource();
            sheet.dataArrived();
            redraw();
        });
        controller.setOnSelectionChanged(() -> {
            if (controller.getModel().getSelectedSeat() != null) tiles.setNotice(null);
            picture.refresh();
            picture.prepare(controller.getModel().getActiveStandFilter());
            refreshView();
        });
        controller.setOnLightingChanged(() -> {
            picture.prepare(controller.getModel().getActiveStandFilter());
            shelf.refreshLight();
            picture.refresh();
            refreshView();
        });
        addEventHandler(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                goBack();
                e.consume();
            }
        });
        widthProperty().addListener((o, was, now) -> redraw());
        heightProperty().addListener((o, was, now) -> {
            shelf.setCardHeight(now.doubleValue() < 730 ? 142 : 178);
            redraw();
        });

        this.frameTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                double dt = lastNanos == 0L ? 0.0 : Math.min(0.1, (now - lastNanos) / 1_000_000_000.0);
                lastNanos = now;
                boolean moved = camera.step(dt);
                picture.tick(dt, moved);
                if (moved) refreshView();
                else if (plates.isVisible()) plates.reposition();
            }
        };
        this.frameTimer.start();
        refreshView();
    }

    private void seatsChanged() {
        dataVersion++;
        picture.setSeats(controller.getModel().getSeats());
        shelf.refreshData();
        plates.rebuild();
    }

    private void redraw() {
        drawn = "";
        refreshView();
    }

    private void goBack() {
        if (sheet.isOpen()) {
            sheet.close();
            return;
        }
        CameraMode mode = camera.getMode();
        if (mode == CameraMode.SEAT_FIRST_PERSON || mode == CameraMode.FLY_TO_SEAT) {
            if (controller.isBallSimActive()) controller.toggleBallSim();
            controller.backToBlockSelection();
        } else if (mode == CameraMode.BLOCK_SELECT || mode == CameraMode.FLY_TO_BLOCK) {
            tiles.setNotice(null);
            controller.backToStadiumOverview();
        }
    }

    // ------------------------------------------------------------------ along the top

    private Node buildHeader(Segments light) {
        HBox bar = new HBox(12);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("header");
        bar.setMaxHeight(USE_PREF_SIZE);
        bar.setPickOnBounds(false);
        var icon = MainWindowView.class.getResourceAsStream("/icons/sics-icon.png");
        if (icon != null) {
            ImageView logo = new ImageView(new Image(icon, 88, 88, true, true));
            logo.setFitWidth(44);
            logo.setFitHeight(44);
            logo.setClip(Parts.rounded(44, 44, 13));
            bar.getChildren().add(logo);
        }
        fixtures.getStyleClass().add("fixtures");
        six.getStyleClass().setAll("toggle-button", "pill");
        six.setOnAction(e -> controller.toggleBallSim());
        source.getStyleClass().setAll("button", "pill", "source-pill");
        source.setGraphic(new Circle(4.5));
        source.setOnAction(e -> sheet.openSource());
        for (Region r : new Region[]{fixtures, six, source, light}) {
            r.setMinWidth(USE_PREF_SIZE);
            r.setMaxHeight(USE_PREF_SIZE);
        }
        light.getStyleClass().add("light-switch");
        bar.getChildren().addAll(new Glass(picture, 24, fixtures), Parts.gap(), new Glass(picture, 23, six),
                new Glass(picture, 23, light), new Glass(picture, 23, source));
        return bar;
    }

    private void showFixtures() {
        fixtures.clear();
        MatchEvent active = controller.getModel().getActiveMatch();
        List<MatchEvent> matches = new ArrayList<>(controller.getModel().getMatches());
        matches.sort(Comparator.comparing(MatchEvent::getMatchDateIso));
        for (MatchEvent m : matches) {
            VBox who = new VBox();
            who.setAlignment(Pos.CENTER_LEFT);
            for (String side : DisplayText.teams(m).replace(" v ", "\nv ").split("\n")) {
                who.getChildren().add(Parts.label(side, "fixture-team"));
            }
            VBox date = new VBox(Parts.label(DisplayText.day(m), "fixture-day"), Parts.label(DisplayText.month(m), "fixture-month"));
            date.setAlignment(Pos.CENTER);
            HBox inside = new HBox(9, date, who);
            inside.setAlignment(Pos.CENTER_LEFT);
            fixtures.add("", inside, active != null && m.getId() == active.getId(), () -> controller.selectMatchAsync(m))
                    .setAccessibleText(DisplayText.teams(m) + ", " + DisplayText.dateAndTime(m));
        }
    }

    private void showSource() {
        String words = switch (controller.getModel().getActiveMode()) {
            case SERVER_SYNC -> "Live from the ticket server";
            case DIRECT_JDBC -> "Live from the database";
            case OFFLINE_DEMO -> controller.getModel().getConnectionStatusText().contains("not connected")
                    ? "Demo seats, no server found" : "Demo seats";
        };
        boolean live = words.startsWith("Live");
        source.setText(live ? "Live" : "Demo seats");
        source.pseudoClassStateChanged(LIVE, live);
        source.setAccessibleText(words + ". Change where seats come from");
        source.setTooltip(new Tooltip(words + ". Click to change."));
    }

    private static void named(ToggleButton b, String words) {
        b.setAccessibleText(words);
        b.setTooltip(new Tooltip(words));
    }

    // ------------------------------------------------------------------ what lies on the ground

    private Pane buildTagLayer() {
        seatTag.setVisible(false);
        Pane layer = new Pane(seatTag);
        layer.setMouseTransparent(true);
        picture.addEventFilter(MouseEvent.MOUSE_MOVED, e -> {
            seatTag.autosize();
            seatTag.relocate(Math.min(e.getX() + 18, getWidth() - seatTag.getWidth() - 8),
                    Math.max(8, e.getY() - seatTag.getHeight() - 16));
        });
        return layer;
    }

    private void refreshView() {
        CameraMode mode = camera.getMode();
        Seat hovered = controller.getModel().getHoveredSeat();
        Seat chosen = controller.getModel().getSelectedSeat();
        plates.setOpacity(sheet.isOpen() ? 0.0 : 1.0);
        plates.reposition();
        String now = mode + "|" + (hovered == null ? "" : hovered.getId()) + "|" + (chosen == null ? "" : chosen.getId() + "" + chosen.getStatus())
                + "|" + controller.getModel().getActiveStandFilter() + "|" + controller.getModel().getLightingMode()
                + "|" + controller.isBallSimActive() + "|" + dataVersion + "|" + sheet.isOpen()
                + "|" + camera.currentShot().getId().startsWith("ring");
        if (now.equals(drawn)) return;
        drawn = now;

        boolean isDay = controller.getModel().getLightingMode() == LightingMode.DAYLIGHT;
        String theme = isDay ? "by-day" : "by-night";
        if (!getStyleClass().contains(theme)) {
            getStyleClass().removeAll("by-day", "by-night");
            getStyleClass().add(theme);
        }
        day.setSelected(isDay);
        lights.setSelected(!isDay);
        six.setSelected(controller.isBallSimActive());
        six.setText(controller.isBallSimActive() ? "Stop the six" : "Watch a six");

        boolean open = sheet.isOpen();
        boolean outside = mode == CameraMode.OVERVIEW || mode == CameraMode.FLY_TO_OVERVIEW;
        boolean seated = mode == CameraMode.SEAT_FIRST_PERSON || mode == CameraMode.FLY_TO_SEAT;
        String standCode = chosen != null ? chosen.getStandCode() : controller.getModel().getActiveStandFilter();
        boolean inStand = !outside && !seated && standCode != null;
        if (outside) tiles.setNotice(null);

        Motion.present(header, !open, 0, -40, 0);
        Motion.present(titles, !open, -30, 0, 0);
        Motion.present(shelf, outside && !open, 0, 90, 80);
        Motion.present(tiles, inStand && !open, 60, 0, 260);
        Motion.present(dock, !outside && !open, 0, 70, 160);
        Motion.present(sheet, open, 0, 0, 0);
        picture.setRoom(inStand ? SeatTiles.WIDTH + EDGE : 0, outside && !open ? SHELF_ROOM : 0);
        StackPane.setMargin(dock, new Insets(0, 0, EDGE, EDGE));

        if (inStand) tiles.refresh(standCode, getHeight() > 770);
        dock.refresh();
        Parts.show(back, !outside);
        showTitles(outside, seated, standCode);

        boolean showTag = hovered != null && picture.isHover() && mode == CameraMode.BLOCK_SELECT && !open;
        if (showTag) {
            boolean taken = hovered.getStatus() == SeatStatus.BOOKED;
            int score = controller.analyzeSeat(hovered).getSightlineScore();
            seatTag.setText("Row " + hovered.getRowLabel() + ", seat " + hovered.getSeatNumber()
                    + (taken ? "\nTaken" : "\n" + DisplayText.taka(hovered.getPriceBdt()) + ", view " + score));
            seatTag.setStyle("-mark: " + (taken ? "#8b93a1" : ViewScale.css(score)) + ";");
            seatTag.autosize();
        }
        seatTag.setVisible(showTag);
    }

    private void showTitles(boolean outside, boolean seated, String standCode) {
        MatchEvent match = controller.getModel().getActiveMatch();
        if (match == null) return;
        String small = "Sylhet International Cricket Stadium, " + DisplayText.dateAndTime(match);
        String large = DisplayText.teams(match);
        if (!outside && standCode != null) {
            for (var s : controller.getModel().getStands()) {
                if (!Objects.equals(s.getCode(), standCode)) continue;
                large = DisplayText.standName(s.getDisplayName());
                small = s.getCompassSide() + " side, " + s.getAvailableSeats() + " of " + s.getTotalSeats() + " seats left";
            }
        }
        if (seated) {
            // One picture serves a block, so it says from which of its seats it was made
            StadiumShot shot = camera.currentShot();
            String seat = shot.getSeatLabel();
            int cut = seat.startsWith("T") ? 2 : 1;
            if (seat.length() > cut) small = "Computer-made view from row " + seat.substring(0, cut) + ", seat " + seat.substring(cut)
                    + " in the middle of block " + shot.getBlockLabel();
        }
        over.setText(small);
        headline.setText(large);
        double room = getWidth() - 2 * EDGE - (outside ? 0 : 66 + (seated ? 0 : SeatTiles.WIDTH + 14));
        double full = getHeight() < 730 ? 42 : outside ? 60 : 46;
        Text measure = new Text(large);
        measure.setFont(Font.font("SICS Board", full));
        double wide = Math.max(1.0, measure.getLayoutBounds().getWidth());
        headline.setStyle("-fx-font-size: " + Math.round(Math.max(24, Math.min(full, full * room / wide * 0.97))) + "px;");
    }

    public void stop() {
        frameTimer.stop();
    }
}
