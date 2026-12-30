package com.sics.core.stadium;

import com.sics.core.model.Seat;

/**
 * Moves between the pictures of the ground the way a camera would: round the ring, down into a block, into a seat.
 * It knows which one or two pictures show, how far in each is, and where a point of a picture lands on screen.
 * Both apps draw from it.
 */
public final class StadiumCamera {

    /** A picture with the point that sits in the middle of the view and how far in it is; 1 just fills the view. */
    public static final class Layer {
        private final StadiumShot shot;
        private final double focusU;
        private final double focusV;
        private final double zoom;
        private final double opacity;

        Layer(StadiumShot shot, double focusU, double focusV, double zoom, double opacity) {
            this.shot = shot;
            this.focusU = focusU;
            this.focusV = focusV;
            this.zoom = zoom;
            this.opacity = opacity;
        }

        public StadiumShot getShot() { return shot; }
        public double getOpacity() { return opacity; }

        /**
         * Left, top, width and height of the picture in a view of this size. (centreX, centreY) is the middle of
         * the part no panel covers. The picture always reaches every edge.
         */
        public double[] place(double viewWidth, double viewHeight, double centreX, double centreY) {
            double h = Math.max(viewHeight, viewWidth / StadiumShot.ASPECT) * zoom;
            double w = h * StadiumShot.ASPECT;
            double left = Math.min(0.0, Math.max(viewWidth - w, centreX - focusU * w));
            double top = Math.min(0.0, Math.max(viewHeight - h, centreY - focusV * h));
            return new double[]{left, top, w, h};
        }
    }

    public static final double MAX_ZOOM = 3.2;
    private static final double TURN_SECONDS_PER_STEP = 0.055;
    private static final double MOVE_SECONDS = 0.95;

    private final int ringSize = StadiumShots.ring().size();
    private CameraMode mode = CameraMode.OVERVIEW;
    private Seat anchor;
    private double ring = ringSize - 1.0;
    private double focusU = 0.5;
    private double focusV = 0.5;
    private double zoom = 1.0;

    // While moving
    private StadiumShot from;
    private StadiumShot to;
    private double fromU;
    private double fromV;
    private double fromZoom;
    private double aimU;
    private double aimV;
    private double aimZoom;
    private double startZoom;
    private double ringStart;
    private double ringTravel;
    private double turnSeconds;
    private double elapsed;

    /** From wherever it is to the seats round this one. */
    public void flyToBlock(Seat seat) {
        StadiumShot target = StadiumShots.ofBlock(seat.getBlockLabel());
        if (target == null) return;
        boolean sameBlock = anchor != null && anchor.getBlockLabel().equals(seat.getBlockLabel());
        CameraMode was = mode;
        anchor = seat;
        if (sameBlock && (was == CameraMode.BLOCK_SELECT || was == CameraMode.FLY_TO_BLOCK)) return;
        boolean outside = was == CameraMode.OVERVIEW || was == CameraMode.FLY_TO_OVERVIEW;
        begin(target, CameraMode.FLY_TO_BLOCK);
        if (outside) {
            turnTo(StadiumShots.ringPositionFacing(seat.getPosX(), seat.getPosZ()));
            from = null;
            aimAt(StadiumShots.ring().get(wrap((int) Math.round(ringStart + ringTravel))), seat, 2.7);
        }
        startZoom = 1.0;
    }

    /** Sits down: towards the seat, then the pitch from there. */
    public void flyToSeat(Seat seat) {
        StadiumShot target = StadiumShots.fromBlock(seat.getBlockLabel());
        if (target == null) return;
        boolean already = (mode == CameraMode.SEAT_FIRST_PERSON || mode == CameraMode.FLY_TO_SEAT)
                && anchor != null && anchor.getBlockLabel().equals(seat.getBlockLabel());
        anchor = seat;
        if (already) return;
        StadiumShot now = currentShot();
        begin(target, CameraMode.FLY_TO_SEAT);
        if (now.getKind() == StadiumShot.Kind.BLOCK) aimAt(now, seat, 2.4);
        startZoom = 1.0;
    }

    public void backToBlockSelect() {
        if (anchor == null) {
            flyToOverview();
            return;
        }
        begin(StadiumShots.ofBlock(anchor.getBlockLabel()), CameraMode.FLY_TO_BLOCK);
        startZoom = 1.35;
    }

    public void flyToOverview() {
        if (mode == CameraMode.OVERVIEW) return;
        if (anchor != null) ring = Math.rint(StadiumShots.ringPositionFacing(anchor.getPosX(), anchor.getPosZ())) % ringSize;
        begin(StadiumShots.ring().get(wrap((int) ring)), CameraMode.FLY_TO_OVERVIEW);
        startZoom = 1.5;
        anchor = null;
    }

    private void begin(StadiumShot target, CameraMode moving) {
        from = currentShot();
        to = target;
        fromU = focusU;
        fromV = focusV;
        fromZoom = zoom;
        aimU = focusU;
        aimV = focusV;
        aimZoom = zoom;
        ringStart = ring;
        ringTravel = 0.0;
        turnSeconds = 0.0;
        elapsed = 0.0;
        mode = moving;
    }

    private void aimAt(StadiumShot shot, Seat seat, double howFarIn) {
        double[] p = shot.project(seat.getPosX(), seat.getPosY(), seat.getPosZ());
        if (p == null) return;
        aimU = clamp(p[0], 0.0, 1.0);
        aimV = clamp(p[1], 0.0, 1.0);
        aimZoom = howFarIn;
    }

    private void turnTo(double position) {
        double d = (position - ring) % ringSize;
        if (d > ringSize / 2.0) d -= ringSize;
        if (d < -ringSize / 2.0) d += ringSize;
        ringTravel = Math.rint(ring + d) - ring;
        turnSeconds = Math.abs(ringTravel) < 0.5 ? 0.0 : 0.25 + Math.abs(ringTravel) * TURN_SECONDS_PER_STEP;
    }

    /** Lets time pass. True while something moves. */
    public boolean step(double seconds) {
        if (!isMoving()) {
            if (mode != CameraMode.OVERVIEW) return false;
            double rest = Math.rint(ring);
            if (dragged || Math.abs(ring - rest) < 1e-3) return false;
            double next = ring + (rest - ring) * Math.min(1.0, seconds * 14.0);
            ring = Math.abs(rest - next) < 0.01 ? wrap((int) rest) : next;
            return true;
        }
        elapsed += Math.max(0.0, seconds);
        if (turnSeconds > 0.0) ring = ringStart + ringTravel * ease(Math.min(1.0, elapsed / turnSeconds));
        if (elapsed >= turnSeconds + MOVE_SECONDS) {
            ring = wrap((int) Math.rint(ring));
            focusU = 0.5;
            focusV = 0.5;
            zoom = 1.0;
            from = null;
            mode = mode == CameraMode.FLY_TO_BLOCK ? CameraMode.BLOCK_SELECT
                    : mode == CameraMode.FLY_TO_SEAT ? CameraMode.SEAT_FIRST_PERSON : CameraMode.OVERVIEW;
        }
        return true;
    }

    public boolean isMoving() {
        return mode == CameraMode.FLY_TO_BLOCK || mode == CameraMode.FLY_TO_SEAT || mode == CameraMode.FLY_TO_OVERVIEW;
    }

    /** The pictures to draw, bottom one first. */
    public Layer[] layers() {
        if (!isMoving()) {
            return mode == CameraMode.OVERVIEW ? ringLayers(focusU, focusV, zoom, 1.0)
                    : new Layer[]{new Layer(currentShot(), focusU, focusV, zoom, 1.0)};
        }
        double t = clamp((elapsed - turnSeconds) / MOVE_SECONDS, 0.0, 1.0);
        double in = ease(t);
        // Zooming evenly means multiplying, not adding
        double z = fromZoom * Math.pow(aimZoom / fromZoom, in);
        double pull = aimZoom > fromZoom ? clamp((z - fromZoom) / (aimZoom - fromZoom) * aimZoom / z, 0.0, 1.0) : in;
        double u = fromU + (aimU - fromU) * pull;
        double v = fromV + (aimV - fromV) * pull;
        double fade = smooth(clamp((t - 0.42) / 0.46, 0.0, 1.0));
        Layer next = new Layer(to, 0.5, 0.5, startZoom + (1.0 - startZoom) * in, fade);
        if (from != null) return new Layer[]{new Layer(from, u, v, z, 1.0), next};
        Layer[] under = ringLayers(u, v, z, 1.0);
        Layer[] all = new Layer[under.length + 1];
        System.arraycopy(under, 0, all, 0, under.length);
        all[under.length] = next;
        return all;
    }

    private Layer[] ringLayers(double u, double v, double z, double opacity) {
        int i = (int) Math.floor(ring);
        // One picture gives way to the next quickly, so that two are rarely seen at once
        double q = smooth(clamp((ring - i - 0.3) / 0.4, 0.0, 1.0));
        Layer a = new Layer(StadiumShots.ring().get(wrap(i)), u, v, z, opacity);
        if (q <= 0.0) return new Layer[]{a};
        Layer b = new Layer(StadiumShots.ring().get(wrap(i + 1)), u, v, z, opacity * q);
        return q >= 1.0 ? new Layer[]{b} : new Layer[]{a, b};
    }

    /** The picture that counts for finding things: the one being shown, or being moved to. */
    public StadiumShot currentShot() {
        switch (mode) {
            case OVERVIEW: return StadiumShots.ring().get(wrap((int) Math.rint(ring)));
            case BLOCK_SELECT: return StadiumShots.ofBlock(anchor.getBlockLabel());
            case SEAT_FIRST_PERSON: return StadiumShots.fromBlock(anchor.getBlockLabel());
            default: return to;
        }
    }

    // ------------------------------------------------------------------ the person's hand

    private boolean dragged;

    /** Between press and release the ring may rest between two pictures. */
    public void setDragged(boolean dragged) {
        this.dragged = dragged;
    }

    /** Drag by a fraction of the view: round the ground from outside, across the picture otherwise. */
    public void drag(double across, double down) {
        if (isMoving()) return;
        if (mode == CameraMode.OVERVIEW && zoom < 1.05) {
            ring = ((ring - across * 14.0) % ringSize + ringSize) % ringSize;
            return;
        }
        focusU = clamp(focusU - across / zoom, 0.0, 1.0);
        focusV = clamp(focusV - down / zoom, 0.0, 1.0);
    }

    /** One picture on or back, for buttons and arrow keys. */
    public void turn(int steps) {
        if (mode == CameraMode.OVERVIEW) ring = wrap((int) Math.rint(ring) + steps);
    }

    public void zoomBy(double factor) {
        if (isMoving()) return;
        zoom = clamp(zoom * factor, 1.0, MAX_ZOOM);
        if (zoom == 1.0) {
            focusU = 0.5;
            focusV = 0.5;
        }
    }

    public CameraMode getMode() { return mode; }
    public double getZoom() { return zoom; }
    public double getRing() { return ring; }

    private int wrap(int i) {
        return ((i % ringSize) + ringSize) % ringSize;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double ease(double t) {
        return t < 0.5 ? 4.0 * t * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 3.0) / 2.0;
    }

    private static double smooth(double t) {
        return t * t * (3.0 - 2.0 * t);
    }
}
