package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.CricketBallPhysics;
import com.sics.core.stadium.StadiumCamera;
import com.sics.core.stadium.StadiumShot;
import com.sics.core.stadium.StadiumShots;
import com.sics.core.stadium.ViewScale;
import com.sics.desktop.controller.MainController;
import com.sics.desktop.model.LightingMode;
import javafx.geometry.Point2D;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The ground itself: pictures that move like a camera, with the seats on sale marked on the real seats in them.
 * What is where comes from the camera each picture was made with, see StadiumShot.
 */
public final class StadiumPictureView extends Pane {

    private static final double REACH = 18.0;
    private static final Color CHOSEN = Color.web("#ff4d3d");

    private final MainController controller;
    private final StadiumCamera camera;
    private final PictureStore pictures;
    private final ImageView[] layers = {new ImageView(), new ImageView(), new ImageView()};
    private final CloudShadows clouds = new CloudShadows();
    private final Canvas marks = new Canvas();
    private final Map<String, List<Seat>> byStand = new HashMap<>();
    private final Map<String, double[][]> outlines = new HashMap<>();
    private Consumer<String> onStandHover = code -> {};
    private final List<Glass> glasses = new ArrayList<>();
    private final Rectangle floor = new Rectangle();
    private double right;
    private double bottom;
    private double rightWanted;
    private double bottomWanted;
    private String litStand;
    private boolean redBall;
    private double sixSeconds = -1.0;
    private double lastX;
    private double lastY;
    private double travelled;

    StadiumPictureView(MainController controller, PictureStore pictures) {
        this.controller = controller;
        this.camera = controller.getCamera();
        this.pictures = pictures;
        setMinSize(0, 0);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);
        for (ImageView v : layers) {
            v.setSmooth(true);
            v.setManaged(false);
            v.setVisible(false);
        }
        marks.setMouseTransparent(true);
        marks.setManaged(false);
        getChildren().addAll(layers);
        floor.setMouseTransparent(true);
        floor.setManaged(false);
        getChildren().addAll(clouds, floor, marks);
        installMouse();
    }

    void setOnStandHover(Consumer<String> handler) { this.onStandHover = handler; }

    /** How much is taken at the right and at the bottom. The picture moves over to the rest of the window. */
    void setRoom(double fromRight, double fromBottom) {
        rightWanted = fromRight;
        bottomWanted = fromBottom;
    }

    void add(Glass glass) { glasses.add(glass); }

    PictureStore getPictures() { return pictures; }

    boolean isDark() { return underLights(); }

    void setRedBall(boolean redBall) { this.redBall = redBall; }

    void setSeats(List<Seat> seats) {
        byStand.clear();
        outlines.clear();
        for (Seat s : seats) byStand.computeIfAbsent(s.getStandCode(), k -> new ArrayList<>()).add(s);
        byStand.forEach((code, list) -> outlines.put(code, outline(list)));
        refresh();
    }

    void lightUp(String standCode) {
        if (java.util.Objects.equals(standCode, litStand)) return;
        litStand = standCode;
        drawMarks();
    }

    private boolean underLights() {
        return controller.getModel().getLightingMode() == LightingMode.FLOODLIT_NIGHT;
    }

    private double centreX() {
        return (getWidth() - right) / 2.0;
    }

    /** Where the picture of a layer is in this view: {x, y, width, height}. */
    double[] place(StadiumCamera.Layer layer) {
        double h = getHeight() - bottom;
        return layer.place(getWidth(), h, centreX(), h / 2.0);
    }

    StadiumCamera.Layer[] shownLayers() { return camera.layers(); }

    private boolean makeRoom(double seconds) {
        double dr = rightWanted - right;
        double db = bottomWanted - bottom;
        if (Math.abs(dr) < 0.4 && Math.abs(db) < 0.4) {
            boolean last = dr != 0.0 || db != 0.0;
            right = rightWanted;
            bottom = bottomWanted;
            return last;
        }
        double part = 1.0 - Math.exp(-seconds * 6.5);
        right += dr * part;
        bottom += db * part;
        return true;
    }

    /** Below the picture the ground runs out into plain light or dark, where the shelf of stands lies. */
    private void drawFloor() {
        double fade = 96.0;
        floor.setVisible(bottom > 1.0);
        if (!floor.isVisible()) return;
        double h = bottom + fade;
        floor.setX(0);
        floor.setY(getHeight() - h);
        floor.setWidth(getWidth());
        floor.setHeight(h);
        floor.setOpacity(Math.min(1.0, bottom / 110.0));
        Color base = Color.web(underLights() ? "#0b0d14" : "#f6f8f7");
        floor.setFill(new javafx.scene.paint.LinearGradient(0, 0, 0, 1, true, javafx.scene.paint.CycleMethod.NO_CYCLE,
                new javafx.scene.paint.Stop(0, Color.color(base.getRed(), base.getGreen(), base.getBlue(), 0)),
                new javafx.scene.paint.Stop(fade / h * 0.55, Color.color(base.getRed(), base.getGreen(), base.getBlue(), 0.62)),
                new javafx.scene.paint.Stop(fade / h * 0.95, base), new javafx.scene.paint.Stop(1, base)));
    }

    /** Called on every frame. */
    void tick(double seconds, boolean moved) {
        if (controller.isBallSimActive()) sixSeconds = sixSeconds < 0 ? 0.0 : sixSeconds + seconds;
        boolean hadSix = !controller.isBallSimActive() && sixSeconds >= 0;
        if (hadSix) sixSeconds = -1.0;
        clouds.setVisible(!underLights() && camera.getMode() == CameraMode.OVERVIEW);
        clouds.drift(seconds);
        if (!waiting && camera.getMode() == CameraMode.OVERVIEW) {
            pictures.loadAhead((int) Math.rint(camera.getRing()), underLights());
        }
        boolean shifted = makeRoom(seconds);
        if (moved || waiting || shifted) refresh();
        else if (sixSeconds >= 0 || hadSix) drawMarks();
        for (Glass g : glasses) g.follow(false);
    }

    private boolean waiting;

    /** Puts the pictures where the camera wants them. A picture still loading leaves the last one standing. */
    void refresh() {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        waiting = false;
        StadiumCamera.Layer[] wanted = camera.layers();
        boolean baseReady = pictures.ready(wanted[0].getShot(), underLights());
        if (!baseReady) {
            waiting = true;
            if (layers[0].getImage() != null) {
                drawMarks();
                return;
            }
        }
        for (int i = 0; i < layers.length; i++) {
            ImageView v = layers[i];
            boolean on = i < wanted.length && wanted[i].getOpacity() > 0.003
                    && pictures.ready(wanted[i].getShot(), underLights());
            if (i < wanted.length && !on && wanted[i].getOpacity() > 0.003) waiting = true;
            v.setVisible(on);
            if (!on) continue;
            Image image = pictures.get(wanted[i].getShot(), underLights());
            if (v.getImage() != image) v.setImage(image);
            double[] r = place(wanted[i]);
            v.setX(r[0]);
            v.setY(r[1]);
            v.setFitWidth(r[2]);
            v.setFitHeight(r[3]);
            v.setOpacity(wanted[i].getOpacity());
        }
        drawFloor();
        for (Glass g : glasses) g.follow(true);
        drawMarks();
    }

    // ------------------------------------------------------------------ finding things

    private StadiumCamera.Layer topLayer() {
        StadiumCamera.Layer[] all = camera.layers();
        return camera.getMode() == CameraMode.OVERVIEW ? all[all.length - 1] : all[0];
    }

    /** Where a point of the stadium is on screen, or null when it is out of sight or the camera is on its way. */
    Point2D project(double x, double y, double z) {
        double[] p = locate(topLayer(), x, y, z);
        return p == null ? null : new Point2D(p[0], p[1]);
    }

    /** {x, y, pixels per metre}. */
    private double[] locate(StadiumCamera.Layer layer, double x, double y, double z) {
        double[] p = layer.getShot().project(x, y, z);
        if (p == null) return null;
        double[] r = place(layer);
        return new double[]{r[0] + p[0] * r[2], r[1] + p[1] * r[3], p[2] * r[3]};
    }

    /** The edge of a stand: along the front row and back along the last. */
    private static double[][] outline(List<Seat> seats) {
        Map<String, List<Seat>> rows = new java.util.LinkedHashMap<>();
        for (Seat s : seats) rows.computeIfAbsent(s.getRowLabel(), k -> new ArrayList<>()).add(s);
        List<List<Seat>> order = new ArrayList<>(rows.values());
        List<double[]> points = new ArrayList<>();
        for (Seat s : order.get(0)) points.add(new double[]{s.getPosX(), s.getPosY() - 0.5, s.getPosZ()});
        List<Seat> back = order.get(order.size() - 1);
        for (int i = back.size() - 1; i >= 0; i--) {
            Seat s = back.get(i);
            points.add(new double[]{s.getPosX() * 1.012, s.getPosY() + 0.7, s.getPosZ() * 1.012});
        }
        return points.toArray(new double[0][]);
    }

    private double[][] onScreen(String standCode) {
        double[][] world = outlines.get(standCode);
        if (world == null) return null;
        StadiumCamera.Layer layer = topLayer();
        double[][] xy = new double[2][world.length];
        for (int i = 0; i < world.length; i++) {
            double[] p = locate(layer, world[i][0], world[i][1], world[i][2]);
            if (p == null) return null;
            xy[0][i] = p[0];
            xy[1][i] = p[1];
        }
        return xy;
    }

    private String standAt(double x, double y) {
        String best = null;
        double nearest = Double.MAX_VALUE;
        StadiumCamera.Layer layer = topLayer();
        for (Map.Entry<String, List<Seat>> e : byStand.entrySet()) {
            for (Seat s : e.getValue()) {
                double[] p = locate(layer, s.getPosX(), s.getPosY(), s.getPosZ());
                if (p == null) continue;
                double d = Math.hypot(p[0] - x, p[1] - y);
                // A stand in front of another counts first
                if (d < 12.0 && d - p[2] * 4.0 < nearest) {
                    nearest = d - p[2] * 4.0;
                    best = e.getKey();
                }
            }
        }
        return best;
    }

    private Seat seatAt(double x, double y) {
        StadiumShot shot = camera.currentShot();
        List<Seat> seats = byStand.getOrDefault(shot.getStandCode(), List.of());
        StadiumCamera.Layer layer = topLayer();
        Seat best = null;
        double nearest = REACH * camera.getZoom();
        for (Seat s : seats) {
            double[] p = locate(layer, s.getPosX(), s.getPosY(), s.getPosZ());
            if (p == null) continue;
            double d = Math.hypot(p[0] - x, p[1] - y);
            if (d < nearest) {
                nearest = d;
                best = s;
            }
        }
        return best;
    }

    private void installMouse() {
        addEventHandler(MouseEvent.MOUSE_PRESSED, e -> {
            lastX = e.getX();
            lastY = e.getY();
            travelled = 0.0;
            camera.setDragged(true);
        });
        addEventHandler(MouseEvent.MOUSE_DRAGGED, e -> {
            double dx = e.getX() - lastX;
            double dy = e.getY() - lastY;
            travelled += Math.hypot(dx, dy);
            lastX = e.getX();
            lastY = e.getY();
            if (travelled < 4.0) return;
            setCursor(Cursor.CLOSED_HAND);
            double h = Math.max(getHeight(), getWidth() / StadiumShot.ASPECT);
            boolean ring = camera.getMode() == CameraMode.OVERVIEW && camera.getZoom() < 1.05;
            camera.drag(ring ? dx / getWidth() : dx / (h * StadiumShot.ASPECT), dy / h);
            controller.cameraMoved();
        });
        addEventHandler(MouseEvent.MOUSE_RELEASED, e -> {
            camera.setDragged(false);
            setCursor(Cursor.DEFAULT);
        });
        setOnScroll(e -> {
            if (e.getDeltaY() == 0) return;
            camera.zoomBy(Math.pow(1.0018, e.getDeltaY()));
            controller.cameraMoved();
        });
        setOnMouseMoved(e -> {
            if (camera.isMoving()) return;
            if (camera.getMode() == CameraMode.OVERVIEW) {
                String code = standAt(e.getX(), e.getY());
                setCursor(code == null ? Cursor.OPEN_HAND : Cursor.HAND);
                lightUp(code);
                onStandHover.accept(code);
            } else if (camera.getMode() == CameraMode.BLOCK_SELECT) {
                Seat seat = seatAt(e.getX(), e.getY());
                setCursor(seat == null ? Cursor.OPEN_HAND : Cursor.HAND);
                if (seat != controller.getModel().getHoveredSeat()) controller.hoverSeat(seat);
            } else {
                setCursor(Cursor.OPEN_HAND);
            }
        });
        setOnMouseExited(e -> {
            lightUp(null);
            onStandHover.accept(null);
            if (controller.getModel().getHoveredSeat() != null) controller.hoverSeat(null);
        });
        setOnMouseClicked(e -> {
            if (travelled >= 4.0 || camera.isMoving()) return;
            if (camera.getMode() == CameraMode.OVERVIEW) {
                String code = standAt(e.getX(), e.getY());
                controller.getModel().getStands().stream().filter(s -> s.getCode().equals(code)).findFirst()
                        .ifPresent(controller::focusStand);
            } else if (camera.getMode() == CameraMode.BLOCK_SELECT) {
                Seat seat = seatAt(e.getX(), e.getY());
                if (seat != null && seat.getStatus() == SeatStatus.AVAILABLE) controller.clickSeat(seat);
            }
        });
    }

    // ------------------------------------------------------------------ drawing on the picture

    private void drawMarks() {
        GraphicsContext g = marks.getGraphicsContext2D();
        g.clearRect(0, 0, marks.getWidth(), marks.getHeight());
        if (camera.getMode() == CameraMode.OVERVIEW && litStand != null) drawStand(g);
        if (camera.getMode() == CameraMode.BLOCK_SELECT) drawSeats(g);
        if (sixSeconds >= 0 && !camera.isMoving()) drawSix(g);
    }

    private void drawStand(GraphicsContext g) {
        double[][] xy = onScreen(litStand);
        if (xy == null) return;
        g.setFill(CHOSEN.deriveColor(0, 1, 1, 0.34));
        g.fillPolygon(xy[0], xy[1], xy[0].length);
        g.setStroke(Color.WHITE);
        g.setLineWidth(2.0);
        g.strokePolygon(xy[0], xy[1], xy[0].length);
    }

    private void drawSeats(GraphicsContext g) {
        StadiumShot shot = camera.currentShot();
        StadiumCamera.Layer layer = topLayer();
        Seat chosen = controller.getModel().getSelectedSeat();
        Seat hovered = controller.getModel().getHoveredSeat();
        for (Seat s : byStand.getOrDefault(shot.getStandCode(), List.of())) {
            double[] p = locate(layer, s.getPosX(), s.getPosY() + 0.12, s.getPosZ());
            if (p == null || p[0] < -20 || p[0] > getWidth() + 20 || p[1] < -20 || p[1] > getHeight() + 20) continue;
            boolean here = s.getBlockLabel().equals(shot.getBlockLabel());
            double r = Math.max(4.0, Math.min(12.0, p[2] * 0.17)) * (here ? 1.0 : 0.72);
            if (s.getStatus() != SeatStatus.AVAILABLE) {
                g.setGlobalAlpha(here ? 0.85 : 0.5);
                g.setStroke(Color.web("#101317"));
                g.setLineWidth(Math.max(1.6, r * 0.45));
                g.strokeLine(p[0] - r * 0.7, p[1] - r * 0.7, p[0] + r * 0.7, p[1] + r * 0.7);
                g.strokeLine(p[0] - r * 0.7, p[1] + r * 0.7, p[0] + r * 0.7, p[1] - r * 0.7);
                continue;
            }
            g.setGlobalAlpha(here ? 1.0 : 0.6);
            g.setFill(Color.color(0, 0, 0, 0.38));
            g.fillOval(p[0] - r - 1.5, p[1] - r - 0.5, 2 * r + 3, 2 * r + 3);
            g.setFill(Color.WHITE);
            g.fillOval(p[0] - r, p[1] - r, 2 * r, 2 * r);
            double in = r * 0.72;
            g.setFill(Color.web(ViewScale.css(controller.analyzeSeat(s).getSightlineScore())));
            g.fillOval(p[0] - in, p[1] - in, 2 * in, 2 * in);
        }
        g.setGlobalAlpha(1.0);
        if (hovered != null && hovered.getStatus() == SeatStatus.AVAILABLE) drawPin(g, layer, hovered, false);
        if (chosen != null) drawPin(g, layer, chosen, true);
    }

    private void drawPin(GraphicsContext g, StadiumCamera.Layer layer, Seat s, boolean chosen) {
        double[] p = locate(layer, s.getPosX(), s.getPosY() + 0.12, s.getPosZ());
        if (p == null) return;
        double r = Math.max(8.0, Math.min(17.0, p[2] * 0.27));
        g.setFill(Color.color(0, 0, 0, 0.35));
        g.fillOval(p[0] - r - 2, p[1] - r, 2 * r + 4, 2 * r + 4);
        g.setFill(Color.WHITE);
        g.fillOval(p[0] - r, p[1] - r, 2 * r, 2 * r);
        g.setFill(CHOSEN);
        double inner = chosen ? r - 3.0 : r * 0.45;
        g.fillOval(p[0] - inner, p[1] - inner, 2 * inner, 2 * inner);
    }

    /** The six flies towards the chosen seat, or over long-on when none is. */
    private void drawSix(GraphicsContext g) {
        Seat target = controller.getModel().getSelectedSeat();
        double tx = target != null ? target.getPosX() : 22.0;
        double tz = target != null ? target.getPosZ() : 78.0;
        StadiumCamera.Layer layer = topLayer();
        Color ball = redBall ? Color.web("#c2203a") : Color.WHITE;
        for (int i = 16; i >= 0; i--) {
            double at = sixSeconds % CricketBallPhysics.CYCLE_DURATION_SEC - i * 0.035;
            if (at < 0) continue;
            double[] w = CricketBallPhysics.sampleBallPosition(at, tx, tz);
            double[] p = locate(layer, w[0], w[1], w[2]);
            if (p == null) continue;
            double r = Math.max(i == 0 ? 4.0 : 2.0, Math.min(26.0, p[2] * 0.13)) * (1.0 - i * 0.045);
            g.setGlobalAlpha(i == 0 ? 1.0 : 0.42 * (1.0 - i / 17.0));
            if (i == 0) {
                g.setFill(Color.color(0, 0, 0, 0.45));
                g.fillOval(p[0] - r - 1.5, p[1] - r - 1.5, 2 * r + 3, 2 * r + 3);
            }
            g.setFill(ball);
            g.fillOval(p[0] - r, p[1] - r, 2 * r, 2 * r);
        }
        g.setGlobalAlpha(1.0);
    }

    /** Gets the pictures the person is likely to want next. */
    void prepare(String standCode) {
        if (standCode == null) return;
        for (Seat s : byStand.getOrDefault(standCode, List.of())) {
            StadiumShot block = StadiumShots.ofBlock(s.getBlockLabel());
            if (block != null) pictures.get(block, underLights());
        }
        pictures.get(StadiumShots.fromBlock(camera.currentShot().getKind() == StadiumShot.Kind.RING
                ? byStand.get(standCode).get(0).getBlockLabel() : camera.currentShot().getBlockLabel()), underLights());
    }

    @Override
    protected void layoutChildren() {
        marks.setWidth(getWidth());
        marks.setHeight(getHeight());
        clouds.resizeRelocate(0, 0, getWidth(), getHeight());
        refresh();
    }
}
