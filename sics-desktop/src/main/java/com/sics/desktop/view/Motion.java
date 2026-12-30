package com.sics.desktop.view;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.value.WritableValue;
import javafx.scene.Node;
import javafx.util.Duration;

/** How things move: quickly off, then settling like something with weight. */
final class Motion {

    /** Without a visible bounce, for anything large. */
    static final Interpolator SETTLE = spring(5.6, 7.0);
    /** A little past the mark and back, for small things under the hand. */
    static final Interpolator LIVELY = spring(11.0, 6.2);

    private Motion() {
    }

    private static Interpolator spring(double swing, double damping) {
        double end = 1.0 - Math.exp(-damping) * (Math.cos(swing) + damping / swing * Math.sin(swing));
        return new Interpolator() {
            @Override
            protected double curve(double t) {
                return (1.0 - Math.exp(-damping * t) * (Math.cos(swing * t) + damping / swing * Math.sin(swing * t))) / end;
            }
        };
    }

    /** Replaces whatever this node was doing under the same name. */
    static void run(Node node, String name, double millis, Interpolator how, Runnable after, Object... valueThenTarget) {
        Object old = node.getProperties().get("motion-" + name);
        if (old instanceof Animation a) a.stop();
        KeyValue[] values = new KeyValue[valueThenTarget.length / 2];
        for (int i = 0; i < values.length; i++) {
            @SuppressWarnings("unchecked")
            WritableValue<Number> v = (WritableValue<Number>) valueThenTarget[2 * i];
            values[i] = new KeyValue(v, (Number) valueThenTarget[2 * i + 1], how);
        }
        Timeline t = new Timeline(new KeyFrame(Duration.millis(millis), values));
        if (after != null) t.setOnFinished(e -> after.run());
        node.getProperties().put("motion-" + name, t);
        t.play();
    }

    /** Comes in from a short way off, or leaves again. What has left takes no clicks. */
    static void present(Node node, boolean on, double fromX, double fromY, double delay) {
        if (Boolean.valueOf(on).equals(node.getProperties().get("present"))) return;
        node.getProperties().put("present", on);
        Object old = node.getProperties().get("motion-present");
        if (old instanceof Animation a) a.stop();
        if (on && !node.isVisible()) {
            node.setOpacity(0.0);
            node.setTranslateX(fromX);
            node.setTranslateY(fromY);
        }
        if (on) node.setVisible(true);
        node.setMouseTransparent(!on);
        Timeline t = new Timeline(new KeyFrame(Duration.millis(on ? 620 : 230),
                new KeyValue(node.translateXProperty(), on ? 0.0 : fromX * 0.6, on ? SETTLE : Interpolator.EASE_IN),
                new KeyValue(node.translateYProperty(), on ? 0.0 : fromY * 0.6, on ? SETTLE : Interpolator.EASE_IN)),
                new KeyFrame(Duration.millis(on ? 260 : 190), new KeyValue(node.opacityProperty(), on ? 1.0 : 0.0)));
        t.setDelay(Duration.millis(on ? delay : 0.0));
        if (!on) t.setOnFinished(e -> node.setVisible(false));
        node.getProperties().put("motion-present", t);
        t.play();
    }
}
