package com.sics.core.stadium;

/**
 * Lightweight 3D cricket delivery and lofted boundary six-hit kinematic simulator
 * rendered directly across SICS's 20.12m center pitch so buyers can test real match ball trajectories
 * from their exact selected seat sightline.
 */
public final class CricketBallPhysics {

    public static final double CYCLE_DURATION_SEC = 4.4;
    private static final double DELIVERY_END = 0.65;
    private static final double FLIGHT_END = 3.25;
    private static final double GRAVITY = 9.81;

    private CricketBallPhysics() {
    }

    /**
     * Samples the 3D ball coordinates [x, y, z] at cycleTimeSec (wrapping cleanly across 4.4s cycles).
     * When targetX/targetZ points toward the active stand, the lofted shot launches in that direction
     * toward ~74m boundary distance so the spectator sees the soaring trajectory directly from their seat.
     */
    public static double[] sampleBallPosition(double elapsedSec, double biasTargetX, double biasTargetZ) {
        double t = ((elapsedSec % CYCLE_DURATION_SEC) + CYCLE_DURATION_SEC) % CYCLE_DURATION_SEC;

        // Normalize target landing zone cleanly onto ~72m boundary rope (defaults to Straight Long-On)
        double len = Math.hypot(biasTargetX, biasTargetZ);
        double dirX = len > 1.0 ? biasTargetX / len : 0.28;
        double dirZ = len > 1.0 ? biasTargetZ / len : 0.96;
        double landX = dirX * 68.0;
        double landZ = dirZ * 74.0;

        if (t <= DELIVERY_END) {
            // Bowler release at North crease (-10.06m) bouncing once at +5.2m onto batter's bat (+9.4m)
            double u = t / DELIVERY_END;
            if (u < 0.72) {
                double s = u / 0.72;
                double x = 0.38 * (1.0 - s) + 0.05 * s;
                double z = -10.1 + 15.3 * s;
                double y = 2.05 * (1.0 - s) * (1.0 - s) + 0.09;
                return new double[]{x, y, z};
            } else {
                double s = (u - 0.72) / 0.28;
                double x = 0.05 * (1.0 - s);
                double z = 5.2 + 4.2 * s;
                double y = 0.09 + 0.86 * s;
                return new double[]{x, y, z};
            }
        }

        if (t <= FLIGHT_END) {
            // Parabolic lofted six-hit trajectory under 9.81 m/s^2 gravity
            double dur = FLIGHT_END - DELIVERY_END;
            double ft = t - DELIVERY_END;
            double u = ft / dur;

            double startX = 0.0;
            double startY = 0.95;
            double startZ = 9.4;

            double vx = (landX - startX) / dur;
            double vz = (landZ - startZ) / dur;
            double vy0 = (0.35 - startY + 0.5 * GRAVITY * dur * dur) / dur;

            double x = startX + vx * ft;
            double z = startZ + vz * ft;
            double y = Math.max(0.18, startY + vy0 * ft - 0.5 * GRAVITY * ft * ft);
            return new double[]{x, y, z};
        }

        // Resting cleanly near boundary skirt before next delivery
        return new double[]{landX, 0.22, landZ};
    }
}
