package com.sics.core.stadium;

import com.sics.core.model.MatchFormat;
import com.sics.core.model.Seat;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StadiumCameraTest {

    private static final List<Seat> SEATS = SeatCoordinateGenerator.generateSeatsForMatch(1L,
            SylhetStadiumBlueprint.defaultStandsForMatch(1L, MatchFormat.BPL_T20));

    @Test
    void everyBlockOnSaleHasItsPicturesAndEverySeatIsInThem() {
        for (Seat s : SEATS) {
            StadiumShot block = StadiumShots.ofBlock(s.getBlockLabel());
            assertNotNull(block, s.getBlockLabel());
            assertNotNull(StadiumShots.fromBlock(s.getBlockLabel()), s.getBlockLabel());
            double[] p = block.project(s.getPosX(), s.getPosY(), s.getPosZ());
            assertNotNull(p);
            assertTrue(p[0] > 0.03 && p[0] < 0.97 && p[1] > 0.03 && p[1] < 0.97,
                    s.summaryLabel() + " is outside its block's picture: " + p[0] + ", " + p[1]);
        }
    }

    @Test
    void seatPicturesLookAtThePitch() {
        for (Seat s : SEATS) {
            double[] p = StadiumShots.fromBlock(s.getBlockLabel()).project(0, 0, 0);
            assertNotNull(p);
            assertEquals(0.5, p[0], 0.02);
            assertTrue(p[1] > 0.4 && p[1] < 0.7);
        }
    }

    @Test
    void facingAStandPutsItOnTheFarSide() {
        Seat west = SEATS.stream().filter(s -> s.getStandCode().equals("WESTERN_GALLERY")).findFirst().orElseThrow();
        StadiumShot shot = StadiumShots.ring().get(
                (int) Math.round(StadiumShots.ringPositionFacing(west.getPosX(), west.getPosZ())) % StadiumShots.ring().size());
        double[] stand = shot.project(west.getPosX(), west.getPosY(), west.getPosZ());
        double[] middle = shot.project(0, 0, 0);
        assertTrue(stand[2] < middle[2], "the stand should be further away than the pitch");
        assertEquals(0.5, stand[0], 0.06);
    }

    @Test
    void goesDownToABlockIntoASeatAndBackOut() {
        StadiumCamera camera = new StadiumCamera();
        Seat seat = SEATS.get(300);
        assertEquals(CameraMode.OVERVIEW, camera.getMode());
        camera.flyToBlock(seat);
        assertEquals(CameraMode.FLY_TO_BLOCK, camera.getMode());
        settle(camera);
        assertEquals(CameraMode.BLOCK_SELECT, camera.getMode());
        assertEquals(seat.getBlockLabel(), camera.currentShot().getBlockLabel());
        camera.flyToSeat(seat);
        settle(camera);
        assertEquals(CameraMode.SEAT_FIRST_PERSON, camera.getMode());
        assertEquals(StadiumShot.Kind.SEAT, camera.currentShot().getKind());
        camera.backToBlockSelect();
        settle(camera);
        assertEquals(CameraMode.BLOCK_SELECT, camera.getMode());
        camera.flyToOverview();
        settle(camera);
        assertEquals(CameraMode.OVERVIEW, camera.getMode());
    }

    @Test
    void picturesAlwaysFillTheView() {
        StadiumCamera camera = new StadiumCamera();
        double[][] views = {{1280, 800}, {960, 640}, {2560, 1000}, {400, 860}};
        camera.flyToBlock(SEATS.get(900));
        for (int i = 0; i < 200; i++) {
            camera.step(0.02);
            for (double[] v : views) {
                for (StadiumCamera.Layer layer : camera.layers()) {
                    double[] r = layer.place(v[0], v[1], v[0] * 0.36, v[1] * 0.5);
                    assertTrue(r[0] <= 1e-6 && r[1] <= 1e-6, "gap at the left or top");
                    assertTrue(r[0] + r[2] >= v[0] - 1e-6 && r[1] + r[3] >= v[1] - 1e-6, "gap at the right or bottom");
                }
            }
        }
    }

    @Test
    void draggingAllTheWayRoundStaysInTheRing() {
        StadiumCamera camera = new StadiumCamera();
        for (int i = 0; i < 500; i++) {
            camera.drag(0.07, 0.0);
            assertTrue(camera.getRing() >= 0 && camera.getRing() < StadiumShots.ring().size());
            assertTrue(camera.layers().length >= 1);
        }
        settle(camera);
        assertEquals(Math.rint(camera.getRing()), camera.getRing(), 1e-9);
    }

    private static void settle(StadiumCamera camera) {
        for (int i = 0; i < 400 && camera.step(0.02); i++) {
            assertNotNull(camera.currentShot());
        }
    }
}
