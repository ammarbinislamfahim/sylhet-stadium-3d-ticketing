package com.sics.core.stadium;

/**
 * One rendered picture of the ground together with the camera that made it, so anything in the stadium
 * can be found in the picture. Pictures are twice as wide as they are high.
 */
public final class StadiumShot {

    public enum Kind { RING, BLOCK, SEAT }

    public static final double ASPECT = 2.0;

    private final String id;
    private final Kind kind;
    private final String standCode;
    private final String blockLabel;
    private final String seatLabel;
    private final double x;
    private final double y;
    private final double z;
    private final double sinYaw;
    private final double cosYaw;
    private final double sinPitch;
    private final double cosPitch;
    private final double tanHalfFov;

    StadiumShot(String id, Kind kind, String standCode, String blockLabel, String seatLabel,
                double x, double y, double z, double yawDeg, double pitchDeg, double verticalFovDeg) {
        this.id = id;
        this.kind = kind;
        this.standCode = standCode;
        this.blockLabel = blockLabel;
        this.seatLabel = seatLabel;
        this.x = x;
        this.y = y;
        this.z = z;
        this.sinYaw = Math.sin(Math.toRadians(yawDeg));
        this.cosYaw = Math.cos(Math.toRadians(yawDeg));
        this.sinPitch = Math.sin(Math.toRadians(pitchDeg));
        this.cosPitch = Math.cos(Math.toRadians(pitchDeg));
        this.tanHalfFov = Math.tan(Math.toRadians(verticalFovDeg / 2.0));
    }

    /**
     * Where a point of the stadium is in the picture: {across, down, size}. Across and down run from 0 to 1;
     * size is how much of the picture's height one metre takes there. Null when the point is behind the camera.
     */
    public double[] project(double px, double py, double pz) {
        double dx = px - x;
        double dy = py - y;
        double dz = pz - z;
        double right = dx * cosYaw + dz * sinYaw;
        double ahead = dx * sinYaw - dz * cosYaw;
        double depth = ahead * cosPitch + dy * sinPitch;
        double up = dy * cosPitch - ahead * sinPitch;
        if (depth < 0.5) return null;
        double perMetre = 0.5 / (tanHalfFov * depth);
        return new double[]{0.5 + right * perMetre / ASPECT, 0.5 - up * perMetre, perMetre};
    }

    /** Resource path of the picture by day or under the floodlights. */
    public String picture(boolean underLights) {
        return "/stadium/" + id + (underLights ? "-night.jpg" : "-day.jpg");
    }

    /** A small blurred copy, for the glass lying over the picture. */
    public String softPicture(boolean underLights) {
        return "/stadium/soft/" + id + (underLights ? "-night.jpg" : "-day.jpg");
    }

    public String getId() { return id; }
    public Kind getKind() { return kind; }
    public String getStandCode() { return standCode; }
    public String getBlockLabel() { return blockLabel; }

    /** Row and number of the seat a SEAT picture was made from, such as "C23". */
    public String getSeatLabel() { return seatLabel; }
}
