package com.sics.core.stadium;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandCategory;
import com.sics.core.model.StandSection;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates deterministic 3D seat coordinates across all 7 SICS stand categories (~1,894 interactive seats).
 */
public final class SeatCoordinateGenerator {

    private SeatCoordinateGenerator() {
    }

    public static List<Seat> generateSeatsForMatch(long matchId, List<StandSection> stands) {
        List<Seat> allSeats = new ArrayList<>();
        long nextSeatId = matchId * 10_000L + 1L;

        for (StandSection stand : stands) {
            StandCategory cat = StandCategory.valueOf(stand.getCode());
            List<Seat> standSeats = switch (cat) {
                case GRAND_STAND_LOWER_WEST ->
                        generateLinearWing(nextSeatId, matchId, stand, -44.0, -14.0, -76.5, -83.0, 2.0, 5.2, 4, 16, "GW-L");
                case GRAND_STAND_LOWER_EAST ->
                        generateLinearWing(nextSeatId, matchId, stand, 14.0, 44.0, -76.5, -83.0, 2.0, 5.2, 4, 16, "GE-L");
                case GRAND_STAND_UPPER_WEST ->
                        generateLinearWing(nextSeatId, matchId, stand, -44.0, -14.0, -84.5, -90.5, 8.2, 11.4, 4, 14, "GW-U");
                case GRAND_STAND_UPPER_EAST ->
                        generateLinearWing(nextSeatId, matchId, stand, 14.0, 44.0, -84.5, -90.5, 8.2, 11.4, 4, 14, "GE-U");
                case SHAHEED_TURAB ->
                        generateCurvedArc(nextSeatId, matchId, stand, -54.0, -18.0, 68.5, 76.5, 76.0, 84.5, 2.0, 6.8, 6, 44, "ST");
                case SHAHEED_ABU_SAYED ->
                        generateCurvedArc(nextSeatId, matchId, stand, -16.0, 22.0, 68.5, 76.5, 76.0, 84.5, 2.0, 6.8, 6, 48, "AS");
                case CLUB_HOUSE_ZERO_WASTE ->
                        generateCurvedArc(nextSeatId, matchId, stand, 24.0, 56.0, 68.5, 75.5, 76.0, 83.5, 2.2, 6.6, 6, 32, "CH-ZW");
                case CLUB_HOUSE_UPPER ->
                        generateCurvedArc(nextSeatId, matchId, stand, 16.0, 56.0, 77.5, 84.5, 85.5, 92.5, 9.2, 13.8, 5, 36, "CH-U");
                case WESTERN_GALLERY ->
                        generateCurvedArc(nextSeatId, matchId, stand, 118.0, 170.0, 68.0, 76.5, 75.5, 84.5, 1.8, 7.2, 7, 40, "WG");
                case GREEN_GALLERY ->
                        generateGreenGallery(nextSeatId, matchId, stand, -166.0, -124.0, 7, 30);
            };
            allSeats.addAll(standSeats);
            nextSeatId += standSeats.size();
        }
        return allSeats;
    }

    private static List<Seat> generateLinearWing(
            long startId, long matchId, StandSection stand,
            double xStart, double xEnd, double zFront, double zBack,
            double yLow, double yHigh, int rows, int seatsPerRow, String blockPrefix) {
        List<Seat> list = new ArrayList<>(rows * seatsPerRow);
        long id = startId;
        for (int r = 0; r < rows; r++) {
            double rowT = rows == 1 ? 0.0 : (double) r / (rows - 1);
            double z = zFront + (zBack - zFront) * rowT;
            double y = yLow + (yHigh - yLow) * rowT;
            String rowLabel = String.valueOf((char) ('A' + r));
            for (int c = 0; c < seatsPerRow; c++) {
                double colT = seatsPerRow == 1 ? 0.5 : (double) c / (seatsPerRow - 1);
                double x = xStart + (xEnd - xStart) * colT;
                String block = blockPrefix + (c < seatsPerRow / 2 ? "1" : "2");
                list.add(new Seat(id++, matchId, stand.getId(), stand.getCode(), stand.getDisplayName(),
                        block, rowLabel, c + 1, stand.getPriceBdt(), x, y, z, SeatStatus.AVAILABLE));
            }
        }
        return list;
    }

    /** Angle convention: 0 deg = East (+X), 90 deg = South (+Z), 180/-180 deg = West (-X), -90 deg = North (-Z). */
    private static List<Seat> generateCurvedArc(
            long startId, long matchId, StandSection stand,
            double degStart, double degEnd,
            double rxInner, double rxOuter,
            double rzInner, double rzOuter,
            double yLow, double yHigh, int rows, int seatsPerRow, String blockPrefix) {
        List<Seat> list = new ArrayList<>(rows * seatsPerRow);
        long id = startId;
        int blocks = 3;
        for (int r = 0; r < rows; r++) {
            double rowT = rows == 1 ? 0.0 : (double) r / (rows - 1);
            double rx = rxInner + (rxOuter - rxInner) * rowT;
            double rz = rzInner + (rzOuter - rzInner) * rowT;
            double y = yLow + (yHigh - yLow) * rowT;
            String rowLabel = String.valueOf((char) ('A' + r));
            for (int c = 0; c < seatsPerRow; c++) {
                double colT = seatsPerRow == 1 ? 0.5 : (double) c / (seatsPerRow - 1);
                double rad = Math.toRadians(degStart + (degEnd - degStart) * colT);
                double x = rx * Math.cos(rad);
                double z = rz * Math.sin(rad);
                int blockIdx = Math.min(blocks, 1 + (c * blocks) / seatsPerRow);
                String block = blockPrefix + blockIdx;
                list.add(new Seat(id++, matchId, stand.getId(), stand.getCode(), stand.getDisplayName(),
                        block, rowLabel, c + 1, stand.getPriceBdt(), x, y, z, SeatStatus.AVAILABLE));
            }
        }
        return list;
    }

    private static List<Seat> generateGreenGallery(
            long startId, long matchId, StandSection stand,
            double degStart, double degEnd, int terraces, int spotsPerTerrace) {
        List<Seat> list = new ArrayList<>(terraces * spotsPerTerrace);
        long id = startId;
        for (int t = 0; t < terraces; t++) {
            double rowT = terraces == 1 ? 0.0 : (double) t / (terraces - 1);
            double rx = 69.0 + 18.0 * rowT;
            double rz = 76.0 + 18.0 * rowT;
            double y = 2.2 + 11.8 * rowT;
            String rowLabel = "T" + (t + 1);
            for (int c = 0; c < spotsPerTerrace; c++) {
                double colT = spotsPerTerrace == 1 ? 0.5 : (double) c / (spotsPerTerrace - 1);
                double rad = Math.toRadians(degStart + (degEnd - degStart) * colT);
                double x = rx * Math.cos(rad);
                double z = rz * Math.sin(rad);
                int blockIdx = Math.min(3, 1 + (c * 3) / spotsPerTerrace);
                list.add(new Seat(id++, matchId, stand.getId(), stand.getCode(), stand.getDisplayName(),
                        "HILL-" + blockIdx, rowLabel, c + 1, stand.getPriceBdt(), x, y, z, SeatStatus.AVAILABLE));
            }
        }
        return list;
    }
}
