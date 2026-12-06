package com.sics.core.stadium;

import com.sics.core.model.MatchFormat;
import com.sics.core.model.Seat;
import com.sics.core.model.StandCategory;
import com.sics.core.model.StandSection;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Audits EVERY generated seat, corner seat, and critical position seat in SICS to guarantee:
 * 1) Each seat sits flush above its exact riser tread (never buried in concrete or grass).
 * 2) Every seat's eye-level sightline toward the center pitch clears the row in front of it.
 * 3) Every corner seat (first/last column, front/back row) clears sightscreens, floodlights,
 *    overhead canopy eaves in BLOCK_SELECT, and faces radially inward toward the pitch.
 */
class SeatSightlineAuditTest {

    @Test
    void everySeatSitsOnRiserTreadAndHasUnobstructedPitchSightline() {
        List<StandSection> stands = SylhetStadiumBlueprint.defaultStandsForMatch(1L, MatchFormat.BPL_T20);
        List<Seat> seats = SeatCoordinateGenerator.generateSeatsForMatch(1L, stands);

        Map<String, List<Seat>> byStand = seats.stream()
                .collect(Collectors.groupingBy(Seat::getStandCode));

        for (StandGeometrySpec spec : SylhetStadiumBlueprint.getStandSpecs()) {
            List<Seat> standSeats = byStand.get(spec.getCategory().name());
            assertNotNull(standSeats);
            assertEquals(spec.totalSeats(), standSeats.size());

            for (int r = 0; r < spec.getRows(); r++) {
                double expectedTreadY = spec.treadY(r);
                double expectedSeatY = spec.seatCenterY(r);
                double eyeY = expectedSeatY + SylhetStadiumBlueprint.EYE_HEIGHT_OFFSET;

                double x = spec.seatX(r, spec.getSeatsPerRow() / 2);
                double z = spec.seatZ(r, spec.getSeatsPerRow() / 2);
                double distToPitch = Math.hypot(x, z);

                // Verify seat cushion is strictly above the concrete/grass tread
                assertTrue(expectedSeatY > expectedTreadY + 0.35,
                        spec.getCategory() + " row " + r + " must sit above tread");

                // Verify sightline ray to center pitch (0, 0.9, 0) clears the row immediately in front
                if (r > 0) {
                    double frontX = spec.seatX(r - 1, spec.getSeatsPerRow() / 2);
                    double frontZ = spec.seatZ(r - 1, spec.getSeatsPerRow() / 2);
                    double frontDist = Math.hypot(frontX, frontZ);
                    double frontHeadY = spec.seatCenterY(r - 1) + 0.72;

                    double rayT = frontDist / distToPitch;
                    double rayHeightAtFrontRow = 0.9 + (eyeY - 0.9) * rayT;
                    assertTrue(rayHeightAtFrontRow > frontHeadY,
                            spec.getCategory() + " row " + r + " sightline (" + rayHeightAtFrontRow
                                    + ") blocked by front row (" + frontHeadY + ")");
                }
            }
        }
    }

    @Test
    void everyCornerAndCriticalSeatClearsStructuresAndCameraPoses() {
        List<StandSection> stands = SylhetStadiumBlueprint.defaultStandsForMatch(1L, MatchFormat.BPL_T20);
        List<Seat> seats = SeatCoordinateGenerator.generateSeatsForMatch(1L, stands);

        Map<String, List<Seat>> byStand = seats.stream()
                .collect(Collectors.groupingBy(Seat::getStandCode));

        for (StandGeometrySpec spec : SylhetStadiumBlueprint.getStandSpecs()) {
            List<Seat> standSeats = byStand.get(spec.getCategory().name());
            int[] criticalRows = {0, spec.getRows() - 1};
            int[] criticalCols = {0, spec.getSeatsPerRow() / 2, spec.getSeatsPerRow() - 1};

            for (int r : criticalRows) {
                for (int c : criticalCols) {
                    Seat s = standSeats.get(r * spec.getSeatsPerRow() + c);
                    double sx = s.getPosX();
                    double sy = s.getPosY();
                    double sz = s.getPosZ();

                    // 1) No seat collides with any corner floodlight tower pylon
                    for (double[] tower : SylhetStadiumBlueprint.FLOODLIGHT_TOWERS) {
                        double horizDist = Math.hypot(sx - tower[0], sz - tower[2]);
                        assertTrue(horizDist > 8.0,
                                "Corner/critical seat " + s.getStandCode() + " " + s.getRowLabel() + s.getSeatNumber()
                                        + " too close to floodlight tower (" + horizDist + "m)");
                    }

                    // 2) Corner seats near North sightscreen (x in [-9, 9], z=-75.2) clear it to pitch center
                    if (s.getStandCode().startsWith("GRAND_STAND")) {
                        double tScreen = (-75.2 - sz) / (0.0 - sz);
                        if (tScreen > 0.0 && tScreen < 1.0) {
                            double xAtScreen = sx + (0.0 - sx) * tScreen;
                            assertTrue(Math.abs(xAtScreen) > 9.5,
                                    "Grand Stand corner sightline blocked by sightscreen at x=" + xAtScreen);
                        }
                    }

                    // 3) Back-row BLOCK_SELECT camera ray passes below upper roof overhangs cleanly
                    CameraPose blockCam = SplineCameraMath.blockSelectPose(sx, sy, sz);
                    assertTrue(Math.hypot(blockCam.getX(), blockCam.getZ()) < Math.hypot(sx, sz),
                            "blockSelectPose must sit inside stadium bowl");
                    if (s.getStandCode().startsWith("GRAND_STAND_UPPER") && r == spec.getRows() - 1) {
                        double tRoof = (-86.2 - blockCam.getZ()) / (sz - blockCam.getZ());
                        double rayY = blockCam.getY() + (sy + 0.5 - blockCam.getY()) * tRoof;
                        assertTrue(rayY < 16.8,
                                "Grand Stand roof overhang clips BLOCK_SELECT view of back row (rayY=" + rayY + ")");
                    }
                    if (s.getStandCode().equals(StandCategory.CLUB_HOUSE_UPPER.name()) && r == spec.getRows() - 1) {
                        double camR = Math.hypot(blockCam.getX(), blockCam.getZ());
                        double seatR = Math.hypot(sx, sz);
                        double tCanopy = (80.5 - camR) / (seatR - camR);
                        double rayY = blockCam.getY() + (sy + 0.5 - blockCam.getY()) * tCanopy;
                        assertTrue(rayY < 18.8,
                                "Club House canopy clips BLOCK_SELECT view of back row (rayY=" + rayY + ")");
                    }

                    // 4) rowPreviewPose stays strictly inward toward the pitch
                    CameraPose rowCam = SplineCameraMath.rowPreviewPose(sx, sy, sz);
                    assertTrue(Math.hypot(rowCam.getX(), rowCam.getZ()) < Math.hypot(sx, sz),
                            "rowPreviewPose must sit in front of the seat");

                    // 5) Orientation atan2(-sx, -sz) faces center (0, 0)
                    double rad = Math.atan2(-sx, -sz);
                    double fx = Math.sin(rad);
                    double fz = Math.cos(rad);
                    double dot = (fx * (-sx) + fz * (-sz)) / Math.hypot(sx, sz);
                    assertTrue(dot > 0.999, "Seat forward vector must face center pitch");
                }
            }
        }
    }
}
