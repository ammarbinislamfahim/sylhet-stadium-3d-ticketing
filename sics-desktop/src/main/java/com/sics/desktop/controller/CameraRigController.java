package com.sics.desktop.controller;

import com.sics.core.model.Seat;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.CameraPose;
import com.sics.core.stadium.SplineCameraMath;
import com.sics.core.stadium.SylhetStadiumBlueprint;

/**
 * Controls the signature video camera choreography:
 * OVERVIEW -> FLY_TO_ROW (glowing row showcase) -> TURN_TO_PITCH -> SEAT_FIRST_PERSON -> FLY_TO_OVERVIEW.
 */
public final class CameraRigController {

    private static final double FLY_ROW_DURATION = 1.25;
    private static final double ROW_HOLD_DURATION = 0.45;
    private static final double TURN_PITCH_DURATION = 0.95;
    private static final double FLY_OVERVIEW_DURATION = 1.45;
    private static final double MIN_PITCH_DEG = -25.0;
    private static final double MAX_PITCH_DEG = 40.0;

    private CameraMode mode = CameraMode.OVERVIEW;
    private CameraPose startPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private CameraPose rowPreviewPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private CameraPose seatedPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private CameraPose targetPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private CameraPose currentPose = SylhetStadiumBlueprint.OVERVIEW_POSE;
    private double transitionElapsed;
    private double overviewOrbitDeg = 0.0;
    private double overviewPitchDeg = -51.5;
    private double overviewDistance = 188.0;

    public void flyToSeat(Seat seat) {
        this.startPose = currentPose;
        this.rowPreviewPose = SplineCameraMath.rowPreviewPose(seat.getPosX(), seat.getPosY(), seat.getPosZ());
        this.seatedPose = SplineCameraMath.seatFirstPersonPose(seat.getPosX(), seat.getPosY(), seat.getPosZ());
        this.targetPose = this.rowPreviewPose;
        this.transitionElapsed = 0.0;
        this.mode = CameraMode.FLY_TO_ROW;
    }

    public void flyToOverview() {
        this.startPose = currentPose;
        this.targetPose = computeOverviewPose();
        this.transitionElapsed = 0.0;
        this.mode = CameraMode.FLY_TO_OVERVIEW;
    }

    public void orbitOverview(double deltaYawDeg, double deltaPitchDeg) {
        if (mode != CameraMode.OVERVIEW) return;
        overviewOrbitDeg = SplineCameraMath.normalizeAngleDeg(overviewOrbitDeg + deltaYawDeg);
        overviewPitchDeg = SplineCameraMath.clamp(overviewPitchDeg + deltaPitchDeg, -78.0, -18.0);
        currentPose = computeOverviewPose();
    }

    public void zoomOverview(double deltaDistance) {
        if (mode != CameraMode.OVERVIEW) return;
        overviewDistance = SplineCameraMath.clamp(overviewDistance + deltaDistance, 85.0, 265.0);
        currentPose = computeOverviewPose();
    }

    public void panFirstPerson(double deltaYawDeg, double deltaPitchDeg) {
        if (mode != CameraMode.SEAT_FIRST_PERSON) return;
        double nextYaw = SplineCameraMath.normalizeAngleDeg(currentPose.getYawDeg() + deltaYawDeg);
        double nextPitch = SplineCameraMath.clamp(currentPose.getPitchDeg() + deltaPitchDeg, MIN_PITCH_DEG, MAX_PITCH_DEG);
        currentPose = new CameraPose(currentPose.getX(), currentPose.getY(), currentPose.getZ(), nextYaw, nextPitch);
    }

    public boolean step(double dtSeconds) {
        double dt = Math.max(0.0, dtSeconds);
        if (mode == CameraMode.FLY_TO_ROW) {
            transitionElapsed += dt;
            if (transitionElapsed < FLY_ROW_DURATION) {
                currentPose = SplineCameraMath.interpolateFlyThrough(
                        startPose, rowPreviewPose, transitionElapsed / FLY_ROW_DURATION);
            } else if (transitionElapsed < FLY_ROW_DURATION + ROW_HOLD_DURATION) {
                currentPose = rowPreviewPose;
            } else {
                startPose = rowPreviewPose;
                targetPose = seatedPose;
                transitionElapsed = 0.0;
                mode = CameraMode.TURN_TO_PITCH;
            }
            return true;
        }
        if (mode == CameraMode.TURN_TO_PITCH) {
            transitionElapsed += dt;
            double t = Math.min(1.0, transitionElapsed / TURN_PITCH_DURATION);
            currentPose = SplineCameraMath.interpolateLinear(startPose, seatedPose, t);
            if (t >= 1.0) {
                mode = CameraMode.SEAT_FIRST_PERSON;
            }
            return true;
        }
        if (mode == CameraMode.FLY_TO_OVERVIEW) {
            transitionElapsed += dt;
            double t = Math.min(1.0, transitionElapsed / FLY_OVERVIEW_DURATION);
            currentPose = SplineCameraMath.interpolateFlyThrough(startPose, targetPose, t);
            if (t >= 1.0) {
                mode = CameraMode.OVERVIEW;
            }
            return true;
        }
        return false;
    }

    private CameraPose computeOverviewPose() {
        double pitchRad = Math.toRadians(-overviewPitchDeg);
        double yawRad = Math.toRadians(overviewOrbitDeg);
        double horiz = overviewDistance * Math.cos(pitchRad);
        double y = overviewDistance * Math.sin(pitchRad);
        double x = -horiz * Math.sin(yawRad);
        double z = horiz * Math.cos(yawRad);
        return SplineCameraMath.lookAt(x, y, z, 0.0, 0.0, 0.0);
    }

    public CameraMode getMode() { return mode; }
    public CameraPose getCurrentPose() { return currentPose; }
}
