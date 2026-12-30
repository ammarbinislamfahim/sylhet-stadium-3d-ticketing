package com.sics.desktop.view;

import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/** A few choices side by side with one marker that slides to the chosen one. */
final class Segments extends StackPane {

    private final Region marker = new Region();
    private final HBox row = new HBox();
    private final ToggleGroup group = new ToggleGroup();
    private boolean placed;

    Segments() {
        getStyleClass().add("segments");
        marker.getStyleClass().add("segment-marker");
        marker.setManaged(false);
        marker.setMouseTransparent(true);
        getChildren().addAll(marker, row);
        row.setPickOnBounds(false);
    }

    void clear() {
        row.getChildren().clear();
        placed = false;
    }

    ToggleButton add(String words, Node graphic, boolean on, Runnable chosen) {
        ToggleButton b = new ToggleButton(words, graphic);
        b.getStyleClass().setAll("toggle-button", "segment");
        b.setAccessibleRole(AccessibleRole.RADIO_BUTTON);
        b.setToggleGroup(group);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setMaxHeight(Double.MAX_VALUE);
        HBox.setHgrow(b, Priority.ALWAYS);
        b.setSelected(on);
        b.setOnAction(e -> {
            boolean fresh = b.isSelected();
            b.setSelected(true);
            if (fresh) chosen.run();
        });
        b.selectedProperty().addListener((o, was, is) -> {
            if (is) slide();
        });
        row.getChildren().add(b);
        return b;
    }

    void select(String words) {
        for (Node n : row.getChildren()) {
            if (n instanceof ToggleButton b && b.getText().equals(words)) b.setSelected(true);
        }
    }

    private void slide() {
        if (!(group.getSelectedToggle() instanceof ToggleButton b) || b.getWidth() <= 0 || getHeight() <= 0) return;
        double x = row.getLayoutX() + b.getLayoutX();
        marker.resize(marker.getWidth(), b.getHeight());
        marker.setLayoutY(row.getLayoutY() + b.getLayoutY());
        if (placed && Math.abs(marker.getPrefWidth() - b.getWidth()) + Math.abs(marker.getTranslateX() - x) < 0.5) return;
        if (!placed) {
            placed = true;
            marker.setPrefWidth(b.getWidth());
            marker.setTranslateX(x);
            marker.resize(b.getWidth(), b.getHeight());
            return;
        }
        Motion.run(marker, "slide", 420, Motion.SETTLE, null, marker.translateXProperty(), x,
                marker.prefWidthProperty(), b.getWidth());
    }

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        marker.resize(marker.getPrefWidth(), marker.getHeight());
        slide();
    }

    {
        marker.prefWidthProperty().addListener((o, was, now) -> marker.resize(now.doubleValue(), marker.getHeight()));
    }
}
