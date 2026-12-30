package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.desktop.controller.MainController;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;

import java.util.List;

/** Small things several views are made of. */
final class Parts {

    static final String SUN = "M12 7a5 5 0 1 0 0 10a5 5 0 1 0 0-10M12 1.5v2.4M12 20.1v2.4M1.5 12h2.4M20.1 12h2.4M4.6 4.6l1.7 1.7M17.7 17.7l1.7 1.7M4.6 19.4l1.7-1.7M17.7 6.3l1.7-1.7";
    static final String LAMPS = "M4 3h16v8H4zM9.3 3v8M14.7 3v8M4 7h16M12 11v11M8 22h8";
    static final String BACK = "M14 5l-7 7l7 7";
    static final String NEXT = "M10 5l7 7l-7 7";

    private Parts() {
    }

    static SVGPath icon(String path) {
        SVGPath p = new SVGPath();
        p.setContent(path);
        p.getStyleClass().add("icon");
        return p;
    }

    static Label label(String words, String... styles) {
        Label l = new Label(words);
        l.getStyleClass().addAll(styles);
        return l;
    }

    /** One label a line, since this face leaves far too much between lines of its own. */
    static VBox lines(String words, String style) {
        VBox box = new VBox();
        box.getStyleClass().add(style + "-lines");
        for (String line : words.split("\n")) box.getChildren().add(label(line, style));
        return box;
    }

    static Button round(String icon, String words, Runnable action) {
        Button b = new Button();
        b.setGraphic(icon(icon));
        b.getStyleClass().setAll("button", "round");
        b.setAccessibleText(words);
        b.setOnAction(e -> action.run());
        return b;
    }

    static Button button(String words, String style, Runnable action) {
        Button b = new Button(words);
        b.getStyleClass().setAll("button", style);
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setOnAction(e -> action.run());
        return b;
    }

    static Region gap() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        r.setMouseTransparent(true);
        return r;
    }

    static Rectangle rounded(double width, double height, double corner) {
        Rectangle r = new Rectangle(width, height);
        r.setArcWidth(corner * 2);
        r.setArcHeight(corner * 2);
        return r;
    }

    /** Fills a box of this size with the middle of a picture, once the picture is there. */
    static void cover(ImageView view, Image image, double width, double height) {
        view.setImage(image);
        view.setFitWidth(width);
        view.setFitHeight(height);
        view.setPreserveRatio(false);
        if (image == null) return;
        Runnable crop = () -> {
            double w = image.getWidth();
            double h = image.getHeight();
            double scale = Math.min(w / width, h / height);
            view.setViewport(new Rectangle2D((w - width * scale) / 2, (h - height * scale) / 2, width * scale, height * scale));
        };
        if (image.getProgress() >= 1.0) crop.run();
        else image.progressProperty().addListener((o, was, now) -> {
            if (now.doubleValue() >= 1.0 && view.getImage() == image) crop.run();
        });
    }

    static int viewOf(MainController controller, List<Seat> seats) {
        return (int) Math.round(seats.stream()
                .mapToInt(s -> controller.analyzeSeat(s).getSightlineScore()).average().orElse(0));
    }

    static void show(Node node, boolean visible) {
        if (node.isVisible() != visible) node.setVisible(visible);
        if (node.isManaged() != visible) node.setManaged(visible);
    }
}
