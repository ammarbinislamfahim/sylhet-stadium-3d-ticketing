package com.sics.core.stadium;

import com.sics.core.model.MatchFormat;
import com.sics.core.model.Seat;
import com.sics.core.model.StandSection;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SeatIntelligenceEngineTest {

    @Test
    void recommendsParetoBestValueSeatsWithinBudgetAndComputesShade() {
        List<StandSection> stands = SylhetStadiumBlueprint.defaultStandsForMatch(1L, MatchFormat.BPL_T20);
        List<Seat> seats = SeatCoordinateGenerator.generateSeatsForMatch(1L, stands);

        List<SeatIntelligenceEngine.SeatReport> under600 =
                SeatIntelligenceEngine.recommendBestValueSeats(seats, 600, true, 5);
        assertEquals(5, under600.size());
        for (SeatIntelligenceEngine.SeatReport r : under600) {
            assertTrue(r.getSeat().getPriceBdt() <= 600);
            assertTrue(r.getSightlineScore() >= 55 && r.getSightlineScore() <= 99);
            assertTrue(r.getDistanceMeters() >= 65.0 && r.getDistanceMeters() <= 105.0);
        }

        List<SeatIntelligenceEngine.SeatReport> bestOverall =
                SeatIntelligenceEngine.recommendBestValueSeats(seats, 0, true, 3);
        assertTrue(bestOverall.get(0).getSightlineScore() >= 85,
                "Top overall seat should deliver high sightline score");
    }

    @Test
    void simulatesCricketDeliveryAndParabolicSixFlightArc() {
        double[] release = CricketBallPhysics.sampleBallPosition(0.0, 20.0, 75.0);
        double[] peakMidFlight = CricketBallPhysics.sampleBallPosition(1.95, 20.0, 75.0);
        double[] landing = CricketBallPhysics.sampleBallPosition(3.5, 20.0, 75.0);

        assertEquals(-10.1, release[2], 0.2, "Delivery starts from North crease");
        assertTrue(peakMidFlight[1] > 7.5, "Lofted six must climb well above pitch height (" + peakMidFlight[1] + ")");
        assertTrue(Math.hypot(landing[0], landing[2]) > 60.0, "Lofted shot reaches boundary rope");
    }
}
