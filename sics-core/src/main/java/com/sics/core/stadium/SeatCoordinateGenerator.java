package com.sics.core.stadium;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandCategory;
import com.sics.core.model.StandSection;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates deterministic 3D seat coordinates directly from StandGeometrySpec so every seat
 * sits flush atop its concrete or grass terrace riser step with guaranteed unobstructed pitch sightlines.
 */
public final class SeatCoordinateGenerator {

    private SeatCoordinateGenerator() {
    }

    public static List<Seat> generateSeatsForMatch(long matchId, List<StandSection> stands) {
        List<Seat> allSeats = new ArrayList<>();
        long nextSeatId = matchId * 10_000L + 1L;

        for (StandSection stand : stands) {
            StandCategory cat = StandCategory.valueOf(stand.getCode());
            StandGeometrySpec spec = SylhetStadiumBlueprint.getSpec(cat);
            List<Seat> standSeats = generateFromSpec(nextSeatId, matchId, stand, spec);
            allSeats.addAll(standSeats);
            nextSeatId += standSeats.size();
        }
        return allSeats;
    }

    private static List<Seat> generateFromSpec(long startId, long matchId, StandSection stand, StandGeometrySpec spec) {
        int rows = spec.getRows();
        int cols = spec.getSeatsPerRow();
        int blocks = spec.isLinearNorthWing() ? 2 : 3;
        boolean isGreen = spec.getCategory() == StandCategory.GREEN_GALLERY;

        List<Seat> list = new ArrayList<>(rows * cols);
        long id = startId;

        for (int r = 0; r < rows; r++) {
            double y = spec.seatCenterY(r);
            String rowLabel = isGreen ? ("T" + (r + 1)) : String.valueOf((char) ('A' + r));
            for (int c = 0; c < cols; c++) {
                double x = spec.seatX(r, c);
                double z = spec.seatZ(r, c);
                int blockIdx = Math.min(blocks, 1 + (c * blocks) / cols);
                String blockLabel = spec.getBlockPrefix() + blockIdx;
                list.add(new Seat(id++, matchId, stand.getId(), stand.getCode(), stand.getDisplayName(),
                        blockLabel, rowLabel, c + 1, stand.getPriceBdt(), x, y, z, SeatStatus.AVAILABLE));
            }
        }
        return list;
    }
}
