package com.sics.desktop.controller;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.CameraPose;
import com.sics.core.stadium.SylhetStadiumBlueprint;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CameraRigControllerTest {

    @Test
    void transitionsBetweenOverviewFlyToRowTurnToPitchFirstPersonAndBack() {
        CameraRigController rig = new CameraRigController();
        assertEquals(CameraMode.OVERVIEW, rig.getMode());
        assertEquals(SylhetStadiumBlueprint.OVERVIEW_POSE.getY(), rig.getCurrentPose().getY(), 1e-6);

        Seat seat = new Seat(1L, 1L, 101L, "GRAND_STAND_UPPER_EAST", "Grand Stand (Upper East)",
                "GE-U1", "A", 1, 2000, 20.0, 9.22, -85.0, SeatStatus.AVAILABLE);

        rig.flyToSeat(seat);
        assertEquals(CameraMode.FLY_TO_ROW, rig.getMode());

        // Step past FLY_ROW + ROW_HOLD into TURN_TO_PITCH
        for (int i = 0; i < 36; i++) {
            rig.step(0.05);
        }
        assertEquals(CameraMode.TURN_TO_PITCH, rig.getMode());

        // Step through TURN_TO_PITCH into SEAT_FIRST_PERSON
        for (int i = 0; i < 25; i++) {
            rig.step(0.05);
        }
        assertEquals(CameraMode.SEAT_FIRST_PERSON, rig.getMode());
        CameraPose seated = rig.getCurrentPose();
        assertEquals(seat.getPosX(), seated.getX(), 1e-4);
        assertEquals(seat.getPosY() + SylhetStadiumBlueprint.EYE_HEIGHT_OFFSET, seated.getY(), 1e-4);

        rig.panFirstPerson(40.0, 200.0);
        assertTrue(rig.getCurrentPose().getPitchDeg() <= 40.0);
        rig.panFirstPerson(0.0, -200.0);
        assertTrue(rig.getCurrentPose().getPitchDeg() >= -25.0);

        rig.flyToOverview();
        assertEquals(CameraMode.FLY_TO_OVERVIEW, rig.getMode());
        for (int i = 0; i < 40; i++) {
            rig.step(0.05);
        }
        assertEquals(CameraMode.OVERVIEW, rig.getMode());
    }
}
