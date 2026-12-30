package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.core.model.StandSection;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.ViewScale;
import com.sics.core.text.DisplayText;
import com.sics.desktop.controller.MainController;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/** Hangs each stand's price on the stand itself, like number plates on a ground's scoreboard. */
public final class PricePlatesLayer extends Pane {

    private static final double STEM = 12.0;
    /** Room for the headline above the ground. */
    private double top() { return getHeight() < 730 ? 146.0 : 172.0; }

    private record Plate(StandSection stand, Point3D anchor, HBox box, Label name, Region stem) {
    }

    private record Spot(Plate plate, Point2D at) {
    }

    private final MainController controller;
    private final Function<Point3D, Point2D> project;
    private final Map<String, Plate> plates = new LinkedHashMap<>();
    private Consumer<String> onHover = code -> {};
    private int budget;

    public PricePlatesLayer(MainController controller, Function<Point3D, Point2D> project) {
        this.controller = controller;
        this.project = project;
        setPickOnBounds(false);
        getStyleClass().add("plates");
    }

    public void setOnHover(Consumer<String> onHover) { this.onHover = onHover; }

    public void rebuild() {
        plates.clear();
        getChildren().clear();
        for (StandSection stand : controller.getModel().getStands()) {
            Point3D anchor = anchorOf(stand.getCode());
            if (anchor == null) continue;
            Label price = new Label(DisplayText.taka(stand.getPriceBdt()));
            price.getStyleClass().add("plate-price");
            Label name = new Label(DisplayText.shortStandName(stand.getCode(), stand.getDisplayName()));
            name.getStyleClass().add("plate-name");
            Parts.show(name, false);
            Circle dot = new Circle(5.5, Color.web(ViewScale.css(Parts.viewOf(controller, controller.getModel().getSeats()
                    .stream().filter(s -> s.getStandCode().equals(stand.getCode())).toList()))));
            HBox box = new HBox(7, dot, price, name);
            box.setAlignment(Pos.CENTER_LEFT);
            box.getStyleClass().add("plate");
            box.setOnMouseClicked(e -> controller.focusStand(stand));
            box.setOnMouseEntered(e -> { highlight(stand.getCode()); onHover.accept(stand.getCode()); });
            box.setOnMouseExited(e -> { highlight(null); onHover.accept(null); });
            Region stem = new Region();
            stem.getStyleClass().add("plate-stem");
            stem.setMouseTransparent(true);
            plates.put(stand.getCode(), new Plate(stand, anchor, box, name, stem));
            getChildren().addAll(stem, box);
        }
        applyBudget();
        reposition();
    }

    /** Highest price that still counts; 0 means every stand does. */
    public void setBudget(int budget) {
        this.budget = budget;
        applyBudget();
    }

    public void highlight(String standCode) {
        for (Plate p : plates.values()) {
            boolean on = p.stand().getCode().equals(standCode);
            p.box().getStyleClass().remove("plate-lit");
            Parts.show(p.name(), on);
            if (on) {
                p.box().getStyleClass().add("plate-lit");
                p.box().toFront();
            }
        }
        reposition();
    }

    private void applyBudget() {
        for (Plate p : plates.values()) {
            boolean over = budget > 0 && p.stand().getPriceBdt() > budget;
            p.box().getStyleClass().remove("plate-over");
            if (over) p.box().getStyleClass().add("plate-over");
        }
    }

    private Point3D anchorOf(String code) {
        double x = 0;
        double y = 0;
        double z = 0;
        int n = 0;
        for (Seat s : controller.getModel().getSeats()) {
            if (!s.getStandCode().equals(code)) continue;
            x += s.getPosX();
            y += s.getPosY();
            z += s.getPosZ();
            n++;
        }
        return n == 0 ? null : new Point3D(x / n, y / n + 0.5, z / n);
    }

    /** Follows the camera. Plates that would cover one another are pushed apart, highest on screen first. */
    public void reposition() {
        CameraMode mode = controller.getCamera().getMode();
        boolean show = mode == CameraMode.OVERVIEW;
        setVisible(show);
        if (!show || getWidth() <= 0) return;

        List<Spot> spots = new ArrayList<>();
        for (Plate p : plates.values()) {
            Point2D at = project.apply(p.anchor());
            boolean inside = at != null && at.getX() > -20 && at.getX() < getWidth() + 20
                    && at.getY() > -20 && at.getY() < getHeight() + 20;
            p.box().setVisible(inside);
            p.stem().setVisible(inside);
            if (inside) spots.add(new Spot(p, at));
        }
        spots.sort(Comparator.comparingDouble(s -> s.at().getY()));
        List<double[]> placed = new ArrayList<>();
        for (Spot spot : spots) {
            Plate p = spot.plate();
            Point2D at = spot.at();
            double w = Math.ceil(p.box().prefWidth(-1));
            double h = Math.ceil(p.box().prefHeight(-1));
            double x = clamp(at.getX() - w / 2, 8, getWidth() - w - 8);
            double y = clamp(at.getY() - h - STEM, top(), Math.max(top(), getHeight() - h - 250));
            for (int tries = 0; tries < plates.size(); tries++) {
                boolean moved = false;
                for (double[] o : placed) {
                    if (x < o[0] + o[2] + 4 && x + w + 4 > o[0] && y < o[1] + o[3] + 4 && y + h + 4 > o[1]) {
                        y = o[1] + o[3] + 4;
                        moved = true;
                    }
                }
                if (!moved) break;
            }
            placed.add(new double[]{x, y, w, h});
            p.box().resizeRelocate(x, y, w, h);
            double stemTop = y + h;
            p.stem().resizeRelocate(at.getX() - 1, stemTop, 2, Math.max(0, at.getY() - stemTop));
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    @Override
    protected void layoutChildren() {
        reposition();
    }
}
