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

class SeatCoordinateGeneratorTest {

    @Test
    void generatesProportionalSeatsInsideStadiumFootprintAndOutsideBoundary() {
        List<StandSection> stands = SylhetStadiumBlueprint.defaultStandsForMatch(1L, MatchFormat.BPL_T20);
        List<Seat> seats = SeatCoordinateGenerator.generateSeatsForMatch(1L, stands);

        assertTrue(seats.size() >= 1500 && seats.size() <= 2500,
                "Expected 1500..2500 interactive seats, got " + seats.size());

        Map<String, Long> perStand = seats.stream()
                .collect(Collectors.groupingBy(Seat::getStandCode, Collectors.counting()));
        for (StandCategory category : StandCategory.values()) {
            assertTrue(perStand.getOrDefault(category.name(), 0L) > 0,
                    "Missing seats for stand " + category.name());
        }

        for (Seat s : seats) {
            double normBoundary = Math.pow(s.getPosX() / SylhetStadiumBlueprint.FIELD_RADIUS_X, 2)
                    + Math.pow(s.getPosZ() / SylhetStadiumBlueprint.FIELD_RADIUS_Z, 2);
            assertTrue(normBoundary > 1.0, "Seat must sit outside boundary oval: " + s.summaryLabel());
            assertTrue(Math.abs(s.getPosX()) <= 115.0 && Math.abs(s.getPosZ()) <= 115.0,
                    "Seat outside stadium footprint: " + s.summaryLabel());
            assertTrue(s.getPosY() > 0.5, "Seat elevation must be above pitch plane");
        }
    }

    @Test
    void greenGalleryTerracesAscendAndPricesMatchFormat() {
        List<StandSection> bplStands = SylhetStadiumBlueprint.defaultStandsForMatch(1L, MatchFormat.BPL_T20);
        List<StandSection> intlStands = SylhetStadiumBlueprint.defaultStandsForMatch(2L, MatchFormat.INTL_TEST);

        int bplGrand = bplStands.stream()
                .filter(s -> s.getCode().equals(StandCategory.GRAND_STAND_UPPER_EAST.name()))
                .findFirst().orElseThrow().getPriceBdt();
        int intlGrand = intlStands.stream()
                .filter(s -> s.getCode().equals(StandCategory.GRAND_STAND_UPPER_EAST.name()))
                .findFirst().orElseThrow().getPriceBdt();

        assertEquals(2000, bplGrand);
        assertEquals(1000, intlGrand);

        List<Seat> greenSeats = SeatCoordinateGenerator.generateSeatsForMatch(1L, bplStands).stream()
                .filter(s -> s.getStandCode().equals(StandCategory.GREEN_GALLERY.name()))
                .toList();
        double minY = greenSeats.stream().mapToDouble(Seat::getPosY).min().orElse(0);
        double maxY = greenSeats.stream().mapToDouble(Seat::getPosY).max().orElse(0);
        assertTrue(maxY - minY >= 8.0, "Green Gallery hillock should ascend at least 8m");
    }
}
