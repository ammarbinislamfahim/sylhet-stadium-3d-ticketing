package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.core.stadium.ViewScale;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

/** The ground from straight above, with what the chosen seat looks across. North is at the top. */
final class GroundPlan extends Canvas {

    private static final double REACH = 104.0;

    GroundPlan(double width, double height) {
        super(width, height);
    }

    void show(Seat seat, int score, boolean dark) {
        GraphicsContext g = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();
        double k = Math.min(w, h) / 2.0 / REACH;
        double cx = w / 2.0;
        double cy = h / 2.0;
        g.clearRect(0, 0, w, h);
        g.setFill(Color.web(dark ? "#1f5a34" : "#5fb565"));
        g.fillOval(cx - 63 * k, cy - 58 * k, 126 * k, 116 * k);
        g.setStroke(Color.color(1, 1, 1, dark ? 0.55 : 0.85));
        g.setLineWidth(1.4);
        g.strokeOval(cx - 60 * k, cy - 55 * k, 120 * k, 110 * k);
        g.setFill(Color.web(dark ? "#cbb98d" : "#ecdcae"));
        g.fillRoundRect(cx - 2.6 * k, cy - 11 * k, 5.2 * k, 22 * k, 2, 2);
        double sx = cx + seat.getPosX() * k;
        double sy = cy + seat.getPosZ() * k;
        double angle = Math.atan2(cy - sy, cx - sx);
        double far = Math.hypot(cx - sx, cy - sy) + 34 * k;
        Color colour = Color.web(ViewScale.css(score));
        double[] xs = {sx, sx + Math.cos(angle - 0.36) * far, sx + Math.cos(angle + 0.36) * far};
        double[] ys = {sy, sy + Math.sin(angle - 0.36) * far, sy + Math.sin(angle + 0.36) * far};
        g.setFill(new LinearGradient(sx, sy, sx + Math.cos(angle) * far, sy + Math.sin(angle) * far, false,
                CycleMethod.NO_CYCLE, new Stop(0, colour.deriveColor(0, 1, 1, 0.85)), new Stop(1, colour.deriveColor(0, 1, 1, 0.0))));
        g.fillPolygon(xs, ys, 3);
        g.setFill(Color.WHITE);
        g.fillOval(sx - 6.5, sy - 6.5, 13, 13);
        g.setFill(Color.web("#ff4d3d"));
        g.fillOval(sx - 4.5, sy - 4.5, 9, 9);
    }
}
