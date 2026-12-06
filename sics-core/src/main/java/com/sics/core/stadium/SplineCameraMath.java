package com.sics.core.stadium;

/** Smooth cubic Bezier fly-through interpolation and shortest-arc yaw math shared by Desktop and Android. */
public final class SplineCameraMath {

    private SplineCameraMath() {
    }

    public static CameraPose lookAt(double camX, double camY, double camZ,
                                    double targetX, double targetY, double targetZ) {
        double dx = targetX - camX;
        double dy = targetY - camY;
        double dz = targetZ - camZ;
        double horiz = Math.hypot(dx, dz);
        double yawDeg = Math.toDegrees(Math.atan2(dx, -dz));
        double pitchDeg = Math.toDegrees(Math.atan2(dy, Math.max(1e-6, horiz)));
        return new CameraPose(camX, camY, camZ, yawDeg, pitchDeg);
    }

    /**
     * Medium-range elevated vantage ~21.5m in front of and ~8.5m above the target block/seat
     * so all rows and seats in the block remain clearly visible below upper roof canopies.
     */
    public static CameraPose blockSelectPose(double seatX, double seatY, double seatZ) {
        double dist = Math.max(1.0, Math.hypot(seatX, seatZ));
        double nx = -seatX / dist;
        double nz = -seatZ / dist;
        double camX = seatX + nx * 21.5;
        double camY = seatY + 8.5;
        double camZ = seatZ + nz * 21.5;
        return lookAt(camX, camY, camZ, seatX, seatY + 0.5, seatZ);
    }

    public static CameraPose rowPreviewPose(double seatX, double seatY, double seatZ) {
        double dist = Math.max(1.0, Math.hypot(seatX, seatZ));
        double nx = -seatX / dist; // unit vector pointing inward toward pitch center
        double nz = -seatZ / dist;
        double camX = seatX + nx * 3.8;
        double camY = seatY + 1.65;
        double camZ = seatZ + nz * 3.8;
        return lookAt(camX, camY, camZ, seatX, seatY + 0.55, seatZ);
    }

    public static CameraPose seatFirstPersonPose(double seatX, double seatY, double seatZ) {
        return lookAt(seatX, seatY + SylhetStadiumBlueprint.EYE_HEIGHT_OFFSET, seatZ, 0.0, 0.9, 0.0);
    }

    public static CameraPose interpolateLinear(CameraPose from, CameraPose to, double rawT) {
        double t = easeInOutCubic(clamp(rawT, 0.0, 1.0));
        return new CameraPose(
                lerp(from.getX(), to.getX(), t),
                lerp(from.getY(), to.getY(), t),
                lerp(from.getZ(), to.getZ(), t),
                lerpAngleDeg(from.getYawDeg(), to.getYawDeg(), t),
                lerp(from.getPitchDeg(), to.getPitchDeg(), t)
        );
    }

    /**
     * Computes a curved arc fly-through between overview and seat pose using a cubic Bezier spline
     * that arcs inward over the stadium bowl rather than clipping straight through gallery risers.
     */
    public static CameraPose interpolateFlyThrough(CameraPose from, CameraPose to, double rawT) {
        double t = clamp(rawT, 0.0, 1.0);
        double eased = easeInOutCubic(t);

        double midX = (from.getX() + to.getX()) * 0.5 * 0.72;
        double midZ = (from.getZ() + to.getZ()) * 0.5 * 0.72;
        double arcHeight = Math.max(from.getY(), to.getY()) * 0.62 + 12.0;

        double c1x = lerp(from.getX(), midX, 0.55);
        double c1y = lerp(from.getY(), arcHeight, 0.65);
        double c1z = lerp(from.getZ(), midZ, 0.55);

        double c2x = lerp(midX, to.getX(), 0.75);
        double c2y = Math.max(to.getY() + 9.0, arcHeight * 0.45);
        double c2z = lerp(midZ, to.getZ(), 0.75);

        double omt = 1.0 - eased;
        double b0 = omt * omt * omt;
        double b1 = 3.0 * omt * omt * eased;
        double b2 = 3.0 * omt * eased * eased;
        double b3 = eased * eased * eased;

        double x = b0 * from.getX() + b1 * c1x + b2 * c2x + b3 * to.getX();
        double y = b0 * from.getY() + b1 * c1y + b2 * c2y + b3 * to.getY();
        double z = b0 * from.getZ() + b1 * c1z + b2 * c2z + b3 * to.getZ();

        double yaw = lerpAngleDeg(from.getYawDeg(), to.getYawDeg(), eased);
        double pitch = lerp(from.getPitchDeg(), to.getPitchDeg(), eased);
        return new CameraPose(x, y, z, yaw, pitch);
    }

    public static double lerpAngleDeg(double aDeg, double bDeg, double t) {
        double delta = normalizeAngleDeg(bDeg - aDeg);
        return normalizeAngleDeg(aDeg + delta * t);
    }

    public static double normalizeAngleDeg(double deg) {
        double wrapped = ((deg + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
        return wrapped == -180.0 ? 180.0 : wrapped;
    }

    public static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double easeInOutCubic(double t) {
        return t < 0.5 ? 4.0 * t * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 3.0) / 2.0;
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
