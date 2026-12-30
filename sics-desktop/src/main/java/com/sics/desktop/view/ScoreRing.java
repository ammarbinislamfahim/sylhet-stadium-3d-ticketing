package com.sics.desktop.view;

import com.sics.core.stadium.ViewScale;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeLineCap;

/** How good the view is: a ring filled as far as the score goes, in the colour of the score. */
final class ScoreRing extends StackPane {

    private final Arc arc = new Arc();
    private final Label number = new Label();
    private final DoubleProperty score = new SimpleDoubleProperty(0.0);

    ScoreRing(double size, double thickness) {
        double r = (size - thickness) / 2.0;
        Circle rail = new Circle(size / 2.0, size / 2.0, r);
        rail.getStyleClass().add("ring-rail");
        rail.setStrokeWidth(thickness);
        arc.setCenterX(size / 2.0);
        arc.setCenterY(size / 2.0);
        arc.setRadiusX(r);
        arc.setRadiusY(r);
        arc.setStartAngle(90);
        arc.setType(ArcType.OPEN);
        arc.setFill(Color.TRANSPARENT);
        arc.setStrokeWidth(thickness);
        arc.setStrokeLineCap(StrokeLineCap.ROUND);
        Pane drawing = new Pane(rail, arc);
        number.getStyleClass().add("ring-number");
        number.setStyle("-fx-font-size: " + Math.round(size * 0.42) + "px;");
        getChildren().addAll(drawing, number);
        setMinSize(size, size);
        setPrefSize(size, size);
        setMaxSize(size, size);
        score.addListener((o, was, now) -> draw());
        draw();
    }

    void setScore(int value, boolean moving) {
        setAccessibleText("View " + value + " out of 100");
        if (moving) Motion.run(this, "score", 700, Motion.SETTLE, null, score, value);
        else score.set(value);
    }

    private void draw() {
        int now = (int) Math.round(score.get());
        arc.setLength(-3.6 * score.get());
        arc.setStroke(Color.web(ViewScale.css(now)));
        number.setText(String.valueOf(now));
    }
}
