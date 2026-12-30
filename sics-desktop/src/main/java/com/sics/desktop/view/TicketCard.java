package com.sics.desktop.view;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.stadium.StadiumShots;
import com.sics.core.text.DisplayText;
import javafx.animation.Interpolator;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;

/** The ticket itself: what you will see on top, then the seat, and a stub that fills in as you type. */
final class TicketCard extends StackPane {

    static final double WIDTH = 310.0;
    private static final double PHOTO = 168.0;
    private static final double TEAR = 330.0;
    private static final double HEIGHT = 414.0;

    private final Label holder = Parts.label("", "ticket-holder");
    private final Label reference = Parts.label("", "ticket-reference");
    private final Rectangle sheen = new Rectangle(150, HEIGHT * 1.6);

    TicketCard(PictureStore pictures, MatchEvent match, Seat seat, boolean dark) {
        getStyleClass().add("ticket");
        ImageView photo = new ImageView();
        Parts.cover(photo, pictures.small(StadiumShots.fromBlock(seat.getBlockLabel()), dark, 760), WIDTH, PHOTO);
        Region dusk = new Region();
        dusk.getStyleClass().add("card-dusk");
        VBox teams = Parts.lines(DisplayText.teams(match).replace(" v ", "\nv "), "ticket-teams");
        teams.setAlignment(Pos.BOTTOM_LEFT);
        StackPane top = new StackPane(photo, dusk, teams);
        top.setMinHeight(PHOTO);
        top.setMaxHeight(PHOTO);

        HBox numbers = new HBox(26, figure("Block", seat.getBlockLabel()), figure("Row", seat.getRowLabel()),
                figure("Seat", String.valueOf(seat.getSeatNumber())));
        VBox middle = new VBox(18, new VBox(Parts.label(DisplayText.standName(seat.getStandName()), "ticket-strong"),
                Parts.label(DisplayText.dateAndTime(match), "ticket-quiet")), numbers);
        middle.getStyleClass().add("ticket-middle");
        middle.setMinHeight(TEAR - PHOTO);
        middle.setMaxHeight(TEAR - PHOTO);

        VBox who = new VBox(holder, reference);
        who.setAlignment(Pos.CENTER_LEFT);
        holder.setMaxWidth(180);
        Label price = Parts.label(DisplayText.taka(seat.getPriceBdt()), "ticket-price");
        price.setMinWidth(Region.USE_PREF_SIZE);
        HBox stub = new HBox(who, Parts.gap(), price);
        stub.setAlignment(Pos.CENTER_LEFT);
        stub.getStyleClass().add("ticket-stub");
        stub.setMinHeight(HEIGHT - TEAR);

        VBox paper = new VBox(top, middle, stub);
        paper.getStyleClass().add("ticket-paper");
        Line tear = new Line(18, TEAR, WIDTH - 18, TEAR);
        tear.getStyleClass().add("ticket-tear");
        tear.setManaged(false);
        sheen.setManaged(false);
        sheen.setRotate(18);
        sheen.setTranslateX(-320);
        sheen.setTranslateY(-HEIGHT * 0.3);
        sheen.setFill(new LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE, new Stop(0, Color.color(1, 1, 1, 0)),
                new Stop(0.5, Color.color(1, 1, 1, 0.75)), new Stop(1, Color.color(1, 1, 1, 0))));
        StackPane cut = new StackPane(paper, tear, sheen);
        Shape outline = Shape.subtract(Parts.rounded(WIDTH, HEIGHT, 26), new Circle(0, TEAR, 11));
        cut.setClip(Shape.subtract(outline, new Circle(WIDTH, TEAR, 11)));
        cut.setMinSize(WIDTH, HEIGHT);
        cut.setMaxSize(WIDTH, HEIGHT);
        getChildren().add(cut);
        setMaxSize(WIDTH, HEIGHT);
        setHolder("");
        reference.setText("Not reserved yet");
    }

    private static VBox figure(String caption, String value) {
        return new VBox(Parts.label(value, "ticket-figure"), Parts.label(caption, "ticket-quiet"));
    }

    void setHolder(String name) {
        holder.setText(name.isBlank() ? "Your name" : name.trim());
        holder.setOpacity(name.isBlank() ? 0.45 : 1.0);
    }

    /** It becomes real: the reference lands and light runs across it once. */
    void reserved(String ref) {
        reference.setText(ref);
        reference.getStyleClass().add("ticket-reference-real");
        Motion.run(sheen, "sheen", 1100, Interpolator.EASE_BOTH, null, sheen.translateXProperty(), WIDTH + 180);
        setScaleX(0.96);
        setScaleY(0.96);
        Motion.run(this, "land", 620, Motion.LIVELY, null, scaleXProperty(), 1.0, scaleYProperty(), 1.0);
    }
}
