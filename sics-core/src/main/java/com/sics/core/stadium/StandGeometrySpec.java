package com.sics.core.stadium;

import com.sics.core.model.StandCategory;

/**
 * Single source of truth for every SICS stand/tier's exact 3D riser geometry.
 * Both SeatCoordinateGenerator and 3D riser mesh builders (JavaFX & Android OpenGL) read from this spec
 * so seats sit flush on stepped concrete/grass risers with zero sinking or clipping.
 */
public final class StandGeometrySpec {

    private final StandCategory category;
    private final boolean linearNorthWing;
    private final double xStart;
    private final double xEnd;
    private final double degStart;
    private final double degEnd;
    private final double rInnerX;
    private final double rOuterX;
    private final double rInnerZ;
    private final double rOuterZ;
    private final double yBase;
    private final double stepRise;
    private final int rows;
    private final int seatsPerRow;
    private final String blockPrefix;

    private StandGeometrySpec(
            StandCategory category, boolean linearNorthWing,
            double xStart, double xEnd,
            double degStart, double degEnd,
            double rInnerX, double rOuterX,
            double rInnerZ, double rOuterZ,
            double yBase, double stepRise,
            int rows, int seatsPerRow, String blockPrefix) {
        this.category = category;
        this.linearNorthWing = linearNorthWing;
        this.xStart = xStart;
        this.xEnd = xEnd;
        this.degStart = degStart;
        this.degEnd = degEnd;
        this.rInnerX = rInnerX;
        this.rOuterX = rOuterX;
        this.rInnerZ = rInnerZ;
        this.rOuterZ = rOuterZ;
        this.yBase = yBase;
        this.stepRise = stepRise;
        this.rows = rows;
        this.seatsPerRow = seatsPerRow;
        this.blockPrefix = blockPrefix;
    }

    public static StandGeometrySpec linearWing(
            StandCategory category, double xStart, double xEnd,
            double zFront, double zBack, double yBase, double stepRise,
            int rows, int seatsPerRow, String blockPrefix) {
        return new StandGeometrySpec(
                category, true, xStart, xEnd, 0, 0,
                zFront, zBack, zFront, zBack,
                yBase, stepRise, rows, seatsPerRow, blockPrefix);
    }

    public static StandGeometrySpec curvedArc(
            StandCategory category, double degStart, double degEnd,
            double rInnerX, double rOuterX, double rInnerZ, double rOuterZ,
            double yBase, double stepRise,
            int rows, int seatsPerRow, String blockPrefix) {
        return new StandGeometrySpec(
                category, false, 0, 0, degStart, degEnd,
                rInnerX, rOuterX, rInnerZ, rOuterZ,
                yBase, stepRise, rows, seatsPerRow, blockPrefix);
    }

    /** Exact top tread elevation (meters) of concrete/grass riser step `rowIndex` (0-based). */
    public double treadY(int rowIndex) {
        return yBase + rowIndex * stepRise;
    }

    /** Seat cushion center Y sits cleanly 0.42m above the tread surface. */
    public double seatCenterY(int rowIndex) {
        return treadY(rowIndex) + 0.42;
    }

    public double rowFraction(int rowIndex) {
        return rows <= 1 ? 0.0 : (double) rowIndex / (rows - 1);
    }

    public double radialX(int rowIndex) {
        return rInnerX + (rOuterX - rInnerX) * rowFraction(rowIndex);
    }

    public double radialZ(int rowIndex) {
        return rInnerZ + (rOuterZ - rInnerZ) * rowFraction(rowIndex);
    }

    public double seatX(int rowIndex, int colIndex) {
        double ct = seatsPerRow <= 1 ? 0.5 : (double) colIndex / (seatsPerRow - 1);
        if (linearNorthWing) {
            return xStart + (xEnd - xStart) * ct;
        }
        double rad = Math.toRadians(degStart + (degEnd - degStart) * ct);
        return radialX(rowIndex) * Math.cos(rad);
    }

    public double seatZ(int rowIndex, int colIndex) {
        double ct = seatsPerRow <= 1 ? 0.5 : (double) colIndex / (seatsPerRow - 1);
        if (linearNorthWing) {
            return rInnerZ + (rOuterZ - rInnerZ) * rowFraction(rowIndex);
        }
        double rad = Math.toRadians(degStart + (degEnd - degStart) * ct);
        return radialZ(rowIndex) * Math.sin(rad);
    }

    public StandCategory getCategory() { return category; }
    public boolean isLinearNorthWing() { return linearNorthWing; }
    public double getXStart() { return xStart; }
    public double getXEnd() { return xEnd; }
    public double getDegStart() { return degStart; }
    public double getDegEnd() { return degEnd; }
    public double getRInnerX() { return rInnerX; }
    public double getROuterX() { return rOuterX; }
    public double getRInnerZ() { return rInnerZ; }
    public double getROuterZ() { return rOuterZ; }
    public double getYBase() { return yBase; }
    public double getStepRise() { return stepRise; }
    public int getRows() { return rows; }
    public int getSeatsPerRow() { return seatsPerRow; }
    public String getBlockPrefix() { return blockPrefix; }
    public int totalSeats() { return rows * seatsPerRow; }
}
