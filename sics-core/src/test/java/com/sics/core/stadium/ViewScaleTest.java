package com.sics.core.stadium;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ViewScaleTest {

    @Test
    void betterViewsAreAlwaysLighter() {
        double last = -1.0;
        for (int score = ViewScale.LOWEST; score <= ViewScale.HIGHEST; score++) {
            int c = ViewScale.colour(score);
            double light = 0.2126 * linear(c >> 16 & 255) + 0.7152 * linear(c >> 8 & 255) + 0.0722 * linear(c & 255);
            assertTrue(light > last, "score " + score + " is not lighter than the one below");
            last = light;
        }
    }

    @Test
    void scoresOffTheScaleTakeItsEnds() {
        assertEquals(ViewScale.colour(ViewScale.LOWEST), ViewScale.colour(10));
        assertEquals(ViewScale.colour(ViewScale.HIGHEST), ViewScale.colour(100));
    }

    private static double linear(int channel) {
        double v = channel / 255.0;
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }
}
