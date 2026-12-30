package com.sics.core.stadium;

/**
 * The colour of a view, from violet for the plainest seat in the ground through teal to lime for the best.
 * It gets lighter all the way, so the order still reads without telling the hues apart.
 */
public final class ViewScale {

    public static final int LOWEST = 55;
    public static final int HIGHEST = 89;
    private static final int[] STOPS = {0x7C4DFF, 0x2F9BFF, 0x18D3C5, 0x6BEB6E, 0xE2FB3B};

    private ViewScale() {
    }

    /** 0xRRGGBB for a sightline score. */
    public static int colour(int score) {
        double t = Math.max(0.0, Math.min(1.0, (score - LOWEST) / (double) (HIGHEST - LOWEST))) * (STOPS.length - 1);
        int i = Math.min(STOPS.length - 2, (int) t);
        double f = t - i;
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            double a = STOPS[i] >> shift & 255;
            double b = STOPS[i + 1] >> shift & 255;
            out |= (int) Math.round(a + (b - a) * f) << shift;
        }
        return out;
    }

    public static String css(int score) {
        return String.format("#%06x", colour(score));
    }

    public static int[] stops() {
        return STOPS.clone();
    }

    /** What the score means, for people who do not see the colour. */
    public static String inWords(int score) {
        return score >= 82 ? "Superb" : score >= 75 ? "Very good" : score >= 66 ? "Good" : "Fair";
    }
}
