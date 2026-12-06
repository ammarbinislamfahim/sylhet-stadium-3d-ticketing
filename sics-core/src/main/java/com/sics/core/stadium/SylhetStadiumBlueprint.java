package com.sics.core.stadium;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.MatchFormat;
import com.sics.core.model.StandCategory;
import com.sics.core.model.StandSection;

import java.util.ArrayList;
import java.util.List;

/**
 * Architectural constants and parametric layout for Sylhet International Cricket Stadium (SICS).
 * Origin (0,0,0) = center of 5-pitch square; Y = up; -Z = North (Grand Stand); +Z = South (Media Center);
 * +X = East (Eastern Gallery); -X = West (Green Gallery & Western Gallery).
 */
public final class SylhetStadiumBlueprint {

    public static final String VENUE_NAME = "Sylhet International Cricket Stadium";
    public static final double FIELD_RADIUS_X = 62.0;
    public static final double FIELD_RADIUS_Z = 70.0;
    public static final double INNER_CIRCLE_RADIUS = 27.43;
    public static final double PITCH_LENGTH = 20.12;
    public static final double PITCH_WIDTH = 3.05;
    public static final double EYE_HEIGHT_OFFSET = 1.15;

    /** 4 corner open-lattice floodlight tower positions (x, y_base, z) and tower height in meters. */
    public static final double[][] FLOODLIGHT_TOWERS = {
            { 79.0, 0.0, -76.0, 44.0 }, // NE corner
            { 79.0, 0.0,  76.0, 44.0 }, // SE corner
            {-79.0, 0.0,  76.0, 44.0 }, // SW corner
            {-84.0, 2.0, -78.0, 46.0 }  // NW corner behind Green Gallery hillock
    };

    public static final CameraPose OVERVIEW_POSE = new CameraPose(0.0, 145.0, 115.0, 0.0, -51.5);

    private SylhetStadiumBlueprint() {
    }

    public static List<MatchEvent> defaultMatches() {
        return List.of(
                new MatchEvent(1L, "BPL T20 • Sylhet Strikers vs. Rangpur Riders",
                        MatchFormat.BPL_T20, "2026-12-18T18:30:00", VENUE_NAME),
                new MatchEvent(2L, "International Test • Bangladesh vs. Sri Lanka",
                        MatchFormat.INTL_TEST, "2027-01-10T09:30:00", VENUE_NAME),
                new MatchEvent(3L, "BPL T20 • Sylhet Strikers vs. Comilla Victorians",
                        MatchFormat.BPL_T20, "2026-12-21T13:30:00", VENUE_NAME)
        );
    }

    public static List<StandSection> defaultStandsForMatch(long matchId, MatchFormat format) {
        List<StandSection> list = new ArrayList<>();
        StandCategory[] cats = StandCategory.values();
        for (int i = 0; i < cats.length; i++) {
            StandCategory cat = cats[i];
            long standId = matchId * 100L + (i + 1);
            int plannedSeats = plannedSeatCount(cat);
            list.add(new StandSection(
                    standId,
                    matchId,
                    cat.name(),
                    cat.getDisplayName(),
                    cat.priceForFormat(format),
                    cat.getCompassSide(),
                    plannedSeats,
                    plannedSeats
            ));
        }
        return list;
    }

    public static int plannedSeatCount(StandCategory cat) {
        return switch (cat) {
            case GRAND_STAND_UPPER_EAST, GRAND_STAND_UPPER_WEST -> 112;
            case GRAND_STAND_LOWER_EAST, GRAND_STAND_LOWER_WEST -> 128;
            case CLUB_HOUSE_ZERO_WASTE -> 192;
            case CLUB_HOUSE_UPPER -> 180;
            case SHAHEED_ABU_SAYED -> 288;
            case SHAHEED_TURAB -> 264;
            case WESTERN_GALLERY -> 280;
            case GREEN_GALLERY -> 210;
        };
    }
}
