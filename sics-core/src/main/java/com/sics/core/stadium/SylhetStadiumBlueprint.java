package com.sics.core.stadium;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.MatchFormat;
import com.sics.core.model.StandCategory;
import com.sics.core.model.StandSection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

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
            { 82.0, 0.0, -78.0, 45.0 }, // NE corner
            { 82.0, 0.0,  78.0, 45.0 }, // SE corner
            {-82.0, 0.0,  78.0, 45.0 }, // SW corner
            {-88.0, 2.0, -80.0, 47.0 }  // NW corner behind Green Gallery hillock
    };

    public static final CameraPose OVERVIEW_POSE = new CameraPose(0.0, 148.0, 118.0, 0.0, -51.5);

    private static final List<StandGeometrySpec> STAND_SPECS = List.of(
            StandGeometrySpec.linearWing(StandCategory.GRAND_STAND_LOWER_WEST, -44.0, -14.0, -76.5, -83.5, 1.6, 0.78, 4, 16, "GW-L"),
            StandGeometrySpec.linearWing(StandCategory.GRAND_STAND_LOWER_EAST,  14.0,  44.0, -76.5, -83.5, 1.6, 0.78, 4, 16, "GE-L"),
            StandGeometrySpec.linearWing(StandCategory.GRAND_STAND_UPPER_WEST, -44.0, -14.0, -85.0, -91.5, 8.8, 0.88, 4, 14, "GW-U"),
            StandGeometrySpec.linearWing(StandCategory.GRAND_STAND_UPPER_EAST,  14.0,  44.0, -85.0, -91.5, 8.8, 0.88, 4, 14, "GE-U"),
            StandGeometrySpec.curvedArc(StandCategory.SHAHEED_TURAB, -54.0, -18.0, 68.5, 76.5, 76.0, 84.5, 1.6, 0.72, 6, 44, "ST"),
            StandGeometrySpec.curvedArc(StandCategory.SHAHEED_ABU_SAYED, -15.5, 22.0, 68.5, 76.5, 76.0, 84.5, 1.6, 0.72, 6, 48, "AS"),
            StandGeometrySpec.curvedArc(StandCategory.CLUB_HOUSE_ZERO_WASTE, 24.5, 56.0, 68.5, 76.5, 76.0, 84.5, 1.6, 0.72, 6, 32, "CH-ZW"),
            StandGeometrySpec.curvedArc(StandCategory.CLUB_HOUSE_UPPER, 15.0, 56.0, 77.5, 85.0, 85.5, 93.0, 9.6, 0.85, 5, 36, "CH-U"),
            StandGeometrySpec.curvedArc(StandCategory.WESTERN_GALLERY, 118.0, 170.0, 68.5, 78.0, 76.0, 85.5, 1.6, 0.76, 7, 40, "WG"),
            StandGeometrySpec.curvedArc(StandCategory.GREEN_GALLERY, -166.0, -124.0, 69.0, 87.0, 76.0, 94.0, 2.0, 1.75, 7, 30, "HILL-")
    );

    private static final Map<StandCategory, StandGeometrySpec> SPEC_BY_CATEGORY = new EnumMap<>(StandCategory.class);
    static {
        for (StandGeometrySpec spec : STAND_SPECS) {
            SPEC_BY_CATEGORY.put(spec.getCategory(), spec);
        }
    }

    private SylhetStadiumBlueprint() {
    }

    public static List<StandGeometrySpec> getStandSpecs() {
        return Collections.unmodifiableList(STAND_SPECS);
    }

    public static StandGeometrySpec getSpec(StandCategory category) {
        return SPEC_BY_CATEGORY.get(category);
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
        StandGeometrySpec spec = SPEC_BY_CATEGORY.get(cat);
        return spec != null ? spec.totalSeats() : 0;
    }
}
