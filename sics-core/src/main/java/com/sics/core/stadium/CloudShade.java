package com.sics.core.stadium;

import java.util.Random;

/** Soft cloud shadows as noise that repeats from left to right; both apps let them drift over a daytime picture. */
public final class CloudShade {

    public static final int SIZE = 128;
    public static final double DARKEST = 0.16;

    private CloudShade() {
    }

    /** How dark each point is, row by row, from 0 to DARKEST. Most of it is clear. */
    public static double[] pattern() {
        double[] sum = new double[SIZE * SIZE];
        for (int cells = 4, step = 0; step < 3; cells *= 2, step++) {
            Random random = new Random(41L + step);
            double[][] grid = new double[cells + 1][cells];
            for (double[] row : grid) for (int i = 0; i < cells; i++) row[i] = random.nextDouble();
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    double gx = x * (double) cells / SIZE;
                    double gy = y * (double) cells / SIZE;
                    int ix = (int) gx;
                    int iy = (int) gy;
                    double fx = soft(gx - ix);
                    double fy = soft(gy - iy);
                    int nx = (ix + 1) % cells;
                    double top = grid[iy][ix] * (1 - fx) + grid[iy][nx] * fx;
                    double low = grid[iy + 1][ix] * (1 - fx) + grid[iy + 1][nx] * fx;
                    sum[y * SIZE + x] += (top * (1 - fy) + low * fy) / (1 << step);
                }
            }
        }
        for (int i = 0; i < sum.length; i++) {
            sum[i] = soft(Math.max(0.0, Math.min(1.0, (sum[i] / 1.75 - 0.5) * 4.5))) * DARKEST;
        }
        return sum;
    }

    private static double soft(double t) {
        return t * t * (3.0 - 2.0 * t);
    }
}
