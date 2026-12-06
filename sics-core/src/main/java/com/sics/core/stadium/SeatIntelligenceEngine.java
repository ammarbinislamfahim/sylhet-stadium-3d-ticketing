package com.sics.core.stadium;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandCategory;

import java.util.Comparator;
import java.util.List;

/**
 * Computes real-time 3D viewing geometry, architectural roof/canopy shade coverage,
 * sightline quality scores (0-100), and Pareto value-per-Taka seat recommendations across all 1,894 SICS seats.
 */
public final class SeatIntelligenceEngine {

    public static final class SeatReport {
        private final Seat seat;
        private final double distanceMeters;
        private final double elevationDeg;
        private final String axisLabel;
        private final String shadeLabel;
        private final int sightlineScore;
        private final double valueIndex;

        public SeatReport(Seat seat, double distanceMeters, double elevationDeg,
                          String axisLabel, String shadeLabel, int sightlineScore, double valueIndex) {
            this.seat = seat;
            this.distanceMeters = distanceMeters;
            this.elevationDeg = elevationDeg;
            this.axisLabel = axisLabel;
            this.shadeLabel = shadeLabel;
            this.sightlineScore = sightlineScore;
            this.valueIndex = valueIndex;
        }

        public Seat getSeat() { return seat; }
        public double getDistanceMeters() { return distanceMeters; }
        public double getElevationDeg() { return elevationDeg; }
        public String getAxisLabel() { return axisLabel; }
        public String getShadeLabel() { return shadeLabel; }
        public int getSightlineScore() { return sightlineScore; }
        public double getValueIndex() { return valueIndex; }

        public String compactSummary() {
            return String.format("%.0fm · %s · %s · View %d/100", distanceMeters, axisLabel, shadeLabel, sightlineScore);
        }
    }

    private SeatIntelligenceEngine() {
    }

    public static SeatReport analyzeSeat(Seat seat, boolean daylightMatch) {
        double x = seat.getPosX();
        double y = seat.getPosY() + SylhetStadiumBlueprint.EYE_HEIGHT_OFFSET;
        double z = seat.getPosZ();
        double dist = Math.max(1.0, Math.hypot(x, z));
        double elevDeg = Math.toDegrees(Math.atan2(Math.max(0.2, y - 0.9), dist));

        // Straight behind bowler's arm (|z/dist| high) gives best cricket tactical visibility
        double straightness = Math.abs(z) / dist;
        String axisLabel;
        if (straightness >= 0.78) {
            axisLabel = "Straight Bowler End";
        } else if (straightness >= 0.45) {
            axisLabel = "Angled Mid-Wicket";
        } else {
            axisLabel = "Square Boundary";
        }

        String code = seat.getStandCode();
        boolean hasRoofCanopy = code.startsWith("GRAND_STAND_UPPER")
                || StandCategory.CLUB_HOUSE_UPPER.name().equals(code);
        boolean partialCanopy = StandCategory.SHAHEED_TURAB.name().equals(code)
                || StandCategory.SHAHEED_ABU_SAYED.name().equals(code)
                || StandCategory.CLUB_HOUSE_ZERO_WASTE.name().equals(code);

        String shadeLabel;
        double shadeScore;
        if (!daylightMatch) {
            shadeLabel = hasRoofCanopy ? "Floodlit · Roof Cover" : "Floodlit Open Air";
            shadeScore = hasRoofCanopy ? 1.0 : 0.92;
        } else if (hasRoofCanopy) {
            shadeLabel = code.startsWith("GRAND_STAND") ? "Full Roof Shade" : "Tensile Sail Shade";
            shadeScore = 1.0;
        } else if (partialCanopy) {
            shadeLabel = "Upper Sail Shade";
            shadeScore = 0.88;
        } else {
            shadeLabel = StandCategory.GREEN_GALLERY.name().equals(code) ? "Hillside Open Sun" : "Open Terrace Sun";
            shadeScore = 0.72;
        }

        // Weighted 3D sightline quality score (0..100), calibrated to SICS 75m..106m bowl radii
        double distScore = Math.max(0.0, Math.min(1.0, (106.0 - dist) / 30.0));
        double elevScore = Math.max(0.0, 1.0 - Math.abs(elevDeg - 7.5) / 14.0);
        double raw = 40.0 * straightness + 26.0 * distScore + 20.0 * elevScore + 14.0 * shadeScore;
        int score = (int) Math.max(55, Math.min(99, Math.round(raw)));

        // Pareto value index: high sightline quality per 100 BDT
        double value = (score * 100.0) / Math.max(50, seat.getPriceBdt());
        return new SeatReport(seat, dist, elevDeg, axisLabel, shadeLabel, score, value);
    }

    /**
     * Recommends the top available seats ranked by sightline quality-per-Taka within maxBudgetBdt
     * (pass maxBudgetBdt <= 0 for unrestricted best overall seat).
     */
    public static List<SeatReport> recommendBestValueSeats(
            List<Seat> seats, int maxBudgetBdt, boolean daylightMatch, int limit) {
        Comparator<SeatReport> bySightlineDesc = Comparator.comparingInt(SeatReport::getSightlineScore).reversed();
        Comparator<SeatReport> byPrimaryDesc = maxBudgetBdt <= 0
                ? bySightlineDesc
                : Comparator.comparingDouble(SeatReport::getValueIndex).reversed().thenComparing(bySightlineDesc);

        return seats.stream()
                .filter(s -> s.getStatus() == SeatStatus.AVAILABLE)
                .filter(s -> maxBudgetBdt <= 0 || s.getPriceBdt() <= maxBudgetBdt)
                .map(s -> analyzeSeat(s, daylightMatch))
                .sorted(byPrimaryDesc.thenComparingInt(r -> r.getSeat().getPriceBdt()))
                .limit(Math.max(1, limit))
                .toList();
    }
}
