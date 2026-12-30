package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.core.model.StandSection;
import com.sics.core.stadium.StadiumShots;
import com.sics.core.text.DisplayText;
import com.sics.desktop.controller.MainController;
import com.sics.desktop.model.LightingMode;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** The stands as what you would see from them, best view first, along the bottom of the ground. */
final class StandShelf extends VBox {

    private static final double CARD = 184.0;

    private record Card(StandSection stand, Button button, ImageView photo, ScoreRing ring, String block, int view) {
    }

    private final MainController controller;
    private final PictureStore pictures;
    private final HBox row = new HBox(12);
    private final ScrollPane strip = new ScrollPane(row);
    private final Slider limit = new Slider();
    private final Label limitWords = Parts.label("", "limit-words");
    private final Button best = Parts.button("Find my best seat", "cta", this::findBest);
    private final Label note = Parts.label("", "shelf-note");
    private final Map<String, Card> cards = new LinkedHashMap<>();
    private int[] prices = {};
    private int budget;
    private double cardHeight = 178.0;
    private Consumer<String> onHover = code -> {};
    private IntConsumer onBudget = most -> {};

    StandShelf(MainController controller, StadiumPictureView picture) {
        this.controller = controller;
        this.pictures = picture.getPictures();
        getStyleClass().add("shelf");
        setPickOnBounds(false);
        setMaxHeight(USE_PREF_SIZE);
        setSpacing(12);

        Label title = Parts.label("Where will you sit?", "shelf-title");
        title.setMinWidth(USE_PREF_SIZE);
        limit.getStyleClass().add("limit");
        limit.setMinorTickCount(0);
        limit.setMajorTickUnit(1);
        limit.setSnapToTicks(true);
        limit.setBlockIncrement(1);
        limit.setPrefWidth(210);
        limit.setMinWidth(120);
        limit.setAccessibleText("Most you want to pay");
        limit.valueProperty().addListener((o, was, now) -> slid(now.doubleValue()));
        limit.skinProperty().addListener((o, was, now) -> paintTrack(limit.getValue() / limit.getMax()));
        limitWords.setMinWidth(104);
        note.setMinWidth(0);
        HBox choose = new HBox(14, new VBox(title, Parts.label("Best view first", "tile-quiet")), limitWords, limit, note);
        choose.setAlignment(Pos.CENTER_LEFT);
        choose.getStyleClass().add("choose");
        HBox.setMargin(limitWords, new javafx.geometry.Insets(0, 0, 0, 14));
        HBox arrows = new HBox(2, Parts.round(Parts.BACK, "Earlier stands", () -> scrollBy(-1)),
                Parts.round(Parts.NEXT, "More stands", () -> scrollBy(1)));
        arrows.getStyleClass().add("arrows");
        HBox head = new HBox(12, new Glass(picture, 27, choose), Parts.gap(), new Glass(picture, 27, arrows), best);
        head.setAlignment(Pos.CENTER_LEFT);
        head.setPickOnBounds(false);
        head.getStyleClass().add("shelf-head");

        strip.getStyleClass().add("strip");
        strip.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        strip.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        strip.setPannable(true);
        strip.setFitToHeight(true);
        // A mouse wheel only turns one way, and the shelf runs the other
        strip.addEventFilter(javafx.scene.input.ScrollEvent.SCROLL, e -> {
            double turn = Math.abs(e.getDeltaX()) > Math.abs(e.getDeltaY()) ? e.getDeltaX() : e.getDeltaY();
            slideTo(strip.getHvalue() - turn * 2.2 / Math.max(1.0, row.getWidth() - strip.getWidth()), 260);
            e.consume();
        });
        row.getStyleClass().add("strip-row");
        getChildren().addAll(head, strip);
    }

    void setOnHover(Consumer<String> handler) { onHover = handler; }
    void setOnBudget(IntConsumer handler) { onBudget = handler; }

    void setCardHeight(double height) {
        if (height == cardHeight) return;
        cardHeight = height;
        if (!cards.isEmpty()) rebuild();
    }

    void refreshData() {
        prices = DisplayText.priceSteps(controller.getModel().getStands());
        budget = 0;
        limit.setMax(Math.max(1, prices.length - 1));
        limit.setValue(limit.getMax());
        rebuild();
        slid(limit.getValue());
    }

    void rebuild() {
        cards.clear();
        row.getChildren().clear();
        List<Card> made = new ArrayList<>();
        for (StandSection stand : controller.getModel().getStands()) {
            List<Seat> seats = controller.getModel().getSeats().stream()
                    .filter(s -> s.getStandCode().equals(stand.getCode())).toList();
            if (!seats.isEmpty()) made.add(card(stand, seats));
        }
        made.sort(Comparator.comparingInt((Card c) -> -c.view()));
        for (Card c : made) {
            cards.put(c.stand().getCode(), c);
            row.getChildren().add(c.button());
        }
        refreshLight();
        dim();
    }

    private Card card(StandSection stand, List<Seat> seats) {
        ImageView photo = new ImageView();
        Region dusk = new Region();
        dusk.getStyleClass().add("card-dusk");
        int view = Parts.viewOf(controller, seats);
        ScoreRing ring = new ScoreRing(44, 4.5);
        ring.getStyleClass().add("on-photo");
        ring.setScore(view, false);
        StackPane.setAlignment(ring, Pos.TOP_RIGHT);
        Label name = Parts.label(DisplayText.standName(stand.getDisplayName()), "card-name");
        name.setWrapText(true);
        Label price = Parts.label(DisplayText.taka(stand.getPriceBdt()), "card-price");
        Label left = Parts.label(stand.getAvailableSeats() == 0 ? "Sold out" : stand.getAvailableSeats() + " left", "card-left");
        HBox foot = new HBox(price, Parts.gap(), left);
        foot.setAlignment(Pos.BASELINE_LEFT);
        VBox words = new VBox(name, foot);
        words.setAlignment(Pos.BOTTOM_LEFT);
        words.getStyleClass().add("card-words");
        StackPane face = new StackPane(photo, dusk, words, ring);
        face.setMinSize(CARD, cardHeight);
        face.setMaxSize(CARD, cardHeight);
        face.setClip(Parts.rounded(CARD, cardHeight, 22));

        Button button = new Button();
        button.setGraphic(face);
        button.getStyleClass().setAll("button", "stand-card");
        button.setAccessibleText(name.getText() + ", " + price.getText() + ", " + left.getText() + ", view " + view + " out of 100");
        button.setOnAction(e -> controller.focusStand(stand));
        button.setOnMouseEntered(e -> {
            lift(stand.getCode());
            onHover.accept(stand.getCode());
        });
        button.setOnMouseExited(e -> {
            lift(null);
            onHover.accept(null);
        });
        button.focusedProperty().addListener((o, was, is) -> {
            if (is && button.isFocusVisible()) reveal(button);
        });
        return new Card(stand, button, photo, ring, MainController.middleOf(seats).getBlockLabel(), view);
    }

    void refreshLight() {
        boolean dark = controller.getModel().getLightingMode() == LightingMode.FLOODLIT_NIGHT;
        for (Card c : cards.values()) {
            Parts.cover(c.photo(), pictures.small(StadiumShots.fromBlock(c.block()), dark, 640), CARD, cardHeight);
        }
    }

    /** The pointer is on this stand, here or on the ground. */
    void lift(String code) {
        cards.forEach((c, card) -> {
            boolean on = c.equals(code);
            Object was = card.button().getProperties().put("lifted", on);
            if (Boolean.valueOf(on).equals(was) || was == null && !on) return;
            Motion.run(card.button(), "lift", on ? 480 : 260, on ? Motion.LIVELY : Motion.SETTLE, null,
                    card.button().translateYProperty(), on ? -9.0 : 0.0);
            if (on) {
                card.ring().setScore(0, false);
                card.ring().setScore(card.view(), true);
            }
        });
    }

    void reveal(String code) {
        Card c = cards.get(code);
        if (c != null) reveal(c.button());
    }

    private void reveal(Button b) {
        double room = row.getWidth() - strip.getViewportBounds().getWidth();
        if (room <= 0) return;
        double at = b.getLayoutX();
        double from = strip.getHvalue() * room;
        double wide = strip.getViewportBounds().getWidth();
        if (at < from + 12) slideTo((at - 24) / room, 380);
        else if (at + CARD > from + wide - 12) slideTo((at + CARD + 24 - wide) / room, 380);
    }

    private void scrollBy(int way) {
        double room = row.getWidth() - strip.getViewportBounds().getWidth();
        if (room > 0) slideTo(strip.getHvalue() + way * strip.getViewportBounds().getWidth() * 0.7 / room, 620);
    }

    private void slideTo(double where, double millis) {
        Motion.run(strip, "slide", millis, Motion.SETTLE, null, strip.hvalueProperty(), Math.max(0, Math.min(1, where)));
    }

    private void slid(double value) {
        if (prices.length == 0) return;
        int at = (int) Math.round(value);
        double part = limit.getMax() == 0 ? 1 : value / limit.getMax();
        paintTrack(part);
        limitWords.setText("Up to\u2002" + DisplayText.taka(prices[Math.min(at, prices.length - 1)]));
        int next = at >= prices.length - 1 ? 0 : prices[at];
        if (next == budget && value != limit.getMax()) return;
        budget = next;
        note.setText("");
        best.setText(budget == 0 ? "Find my best seat" : "Best seat for\u2002" + DisplayText.taka(budget));
        dim();
        // The first stand within the limit comes into sight
        double room = row.getWidth() - strip.getViewportBounds().getWidth();
        cards.values().stream().filter(c -> budget == 0 || c.stand().getPriceBdt() <= budget).findFirst()
                .ifPresent(c -> { if (room > 0) slideTo((c.button().getLayoutX() - 22) / room, 480); });
        onBudget.accept(budget);
    }

    /** The bar is lit as far as the handle has come. */
    private void paintTrack(double part) {
        javafx.scene.Node track = limit.lookup(".track");
        if (track == null) return;
        long at = Math.round(part * 100);
        track.setStyle("-fx-background-color: linear-gradient(to right, -coral 0%, -amber " + at + "%, -rail " + at + "%, -rail 100%);");
    }

    private void dim() {
        for (Card c : cards.values()) {
            boolean over = budget > 0 && c.stand().getPriceBdt() > budget;
            Motion.run(c.button(), "dim", 240, Motion.SETTLE, null, c.button().opacityProperty(), over ? 0.3 : 1.0);
        }
    }

    private void findBest() {
        if (controller.recommendAndFocusBestSeat(budget) == null) note.setText("No free seat at that price");
    }
}
