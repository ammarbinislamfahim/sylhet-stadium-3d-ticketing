package com.sics.core.stadium;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SplineCameraMathTest {

    @Test
    void interpolatesEndpointsAndTakesShortestYawPathAcrossWraparound() {
        CameraPose start = new CameraPose(0, 145, 115, -170.0, -45.0);
        CameraPose end = new CameraPose(-75, 8.5, -55, 170.0, -5.0);

        CameraPose atZero = SplineCameraMath.interpolateFlyThrough(start, end, 0.0);
        CameraPose atOne = SplineCameraMath.interpolateFlyThrough(start, end, 1.0);
        CameraPose atMid = SplineCameraMath.interpolateFlyThrough(start, end, 0.5);

        assertEquals(start.getX(), atZero.getX(), 1e-6);
        assertEquals(start.getY(), atZero.getY(), 1e-6);
        assertEquals(start.getZ(), atZero.getZ(), 1e-6);
        assertEquals(end.getX(), atOne.getX(), 1e-6);
        assertEquals(end.getY(), atOne.getY(), 1e-6);
        assertEquals(end.getZ(), atOne.getZ(), 1e-6);

        // Shortest path between -170 deg and +170 deg passes through +/-180 deg, never 0 deg
        assertTrue(Math.abs(atMid.getYawDeg()) > 160.0,
                "Expected shortest-arc yaw near +/-180 deg, got " + atMid.getYawDeg());
    }

    @Test
    void lookAtPoseFacesPitchCenter() {
        CameraPose pose = SplineCameraMath.lookAt(-80.0, 10.0, 0.0, 0.0, 1.0, 0.0);
        // Looking from West (-80, 10, 0) toward East/origin (0, 1, 0) -> yaw ~ +90 deg (+X)
        assertEquals(90.0, pose.getYawDeg(), 0.5);
        assertTrue(pose.getPitchDeg() < 0.0, "Looking downward toward pitch should have negative pitch");
    }
}
