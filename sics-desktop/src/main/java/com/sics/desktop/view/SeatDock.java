package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.stadium.ViewScale;
import com.sics.core.text.DisplayText;
import com.sics.desktop.controller.MainController;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/** The one bar under the ground: the seat, its price, and the two things to do with it. */
final class SeatDock extends Glass {

    private final MainController controller;
    private final HBox inside = new HBox(20);
    private final Label row = Parts.label("", "dock-number");
    private final Label seat = Parts.label("", "dock-number");
    private final Label price = Parts.label("", "dock-number");
    private final Circle dot = new Circle(6);
    private final Label view = Parts.label("", "dock-caption");
    private final Label none = Parts.label("", "dock-hint");
    private final Button best;
    private final Button sit;
    private final Button reserve;
    private final Node chosenPart;

    SeatDock(MainController controller, StadiumPictureView picture, Runnable onReserve) {
        super(picture, 28);
        this.controller = controller;
        best = Parts.button("Pick the best seat here", "cta", () -> {
            String code = standCode();
            if (code != null && controller.pickBestSeatInStand(code) == null) none.setText("Every seat here is taken");
        });
        sit = Parts.button("Sit here", "ghost", () -> {
            if (seated()) controller.backToBlockSelection();
            else controller.previewSelectedSeatIn3D();
        });
        reserve = Parts.button("Reserve", "cta", onReserve);
        HBox grade = new HBox(7, dot, view);
        grade.setAlignment(Pos.CENTER_LEFT);
        Region line = new Region();
        line.getStyleClass().add("dock-line");
        HBox numbers = new HBox(18, pair("Row", row), pair("Seat", seat), line, new VBox(price, grade));
        numbers.setAlignment(Pos.CENTER_LEFT);
        numbers.setMinWidth(Region.USE_PREF_SIZE);
        chosenPart = numbers;
        none.setMinWidth(0);
        Region gap = Parts.gap();
        gap.setMinWidth(24);
        inside.getChildren().addAll(numbers, none, gap, best, sit, reserve);
        inside.setAlignment(Pos.CENTER_LEFT);
        inside.getStyleClass().add("dock");
        getChildren().add(inside);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
    }

    private static VBox pair(String caption, Label value) {
        return new VBox(value, Parts.label(caption, "dock-caption"));
    }

    private String standCode() {
        return controller.getModel().getActiveStandFilter();
    }

    private boolean seated() {
        return switch (controller.getCamera().getMode()) {
            case SEAT_FIRST_PERSON, FLY_TO_SEAT -> true;
            default -> false;
        };
    }

    void refresh() {
        Seat s = controller.getModel().getSelectedSeat();
        boolean seated = seated();
        Parts.show(chosenPart, s != null);
        Parts.show(none, s == null);
        Parts.show(best, s == null && !seated);
        Parts.show(sit, s != null || seated);
        Parts.show(reserve, s != null);
        sit.setText(seated ? "Stand up" : "Sit here");
        if (s == null) {
            none.setText(seated ? "The view from the middle of this block" : "Click a seat, in the stand or on the plan");
            return;
        }
        int score = controller.analyzeSeat(s).getSightlineScore();
        row.setText(s.getRowLabel());
        seat.setText(String.valueOf(s.getSeatNumber()));
        price.setText(DisplayText.taka(s.getPriceBdt()));
        dot.setFill(Color.web(ViewScale.css(score)));
        view.setText(ViewScale.inWords(score) + " view");
        boolean free = s.getStatus() == SeatStatus.AVAILABLE;
        reserve.setDisable(!free);
        reserve.setText(free ? "Reserve" : "Taken");
    }
}
