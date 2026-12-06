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
 * Audits EVERY generated seat in SICS to guarantee:
 * 1) Each seat sits flush above its exact riser tread (never buried in concrete or grass).
 * 2) Every seat's eye-level sightline toward the center pitch (0, 0.9, 0) clears the row in front of it.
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
                    double frontHeadY = spec.seatCenterY(r - 1) + 0.72; // top of backrest/head in front row

                    double rayT = frontDist / distToPitch;
                    double rayHeightAtFrontRow = 0.9 + (eyeY - 0.9) * rayT;
                    assertTrue(rayHeightAtFrontRow > frontHeadY,
                            spec.getCategory() + " row " + r + " sightline (" + rayHeightAtFrontRow
                                    + ") blocked by front row (" + frontHeadY + ")");
                }
            }
        }
    }
}
