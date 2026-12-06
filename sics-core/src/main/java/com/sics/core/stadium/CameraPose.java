package com.sics.core.stadium;

/** Immutable 3D camera position and orientation (yaw around Y in degrees, pitch in degrees). */
public final class CameraPose {
    private final double x;
    private final double y;
    private final double z;
    private final double yawDeg;
    private final double pitchDeg;

    public CameraPose(double x, double y, double z, double yawDeg, double pitchDeg) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.yawDeg = yawDeg;
        this.pitchDeg = pitchDeg;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getZ() { return z; }
    public double getYawDeg() { return yawDeg; }
    public double getPitchDeg() { return pitchDeg; }
}
