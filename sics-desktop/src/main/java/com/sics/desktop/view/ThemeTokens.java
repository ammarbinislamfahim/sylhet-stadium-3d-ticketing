package com.sics.desktop.view;

import javafx.scene.paint.Color;

/**
 * Centralized UI & 3D material palette derived from unslop + ui-ux-pro-max
 * ("Nocturnal Architectural Stadium": deep obsidian-graphite ramp + tungsten championship gold).
 */
public final class ThemeTokens {

    private ThemeTokens() {
    }

    // 2D HUD Palette (Obsidian-Graphite neutral ramp + single Championship Gold accent)
    public static final String HUD_SURFACE = "rgba(13, 15, 20, 0.88)";
    public static final String HUD_SURFACE_RAISED = "rgba(22, 26, 34, 0.90)";
    public static final String HUD_BORDER = "rgba(244, 244, 245, 0.11)";
    public static final String TEXT_PRIMARY = "#F4F4F5";
    public static final String TEXT_SECONDARY = "#A1A1AA";
    public static final String ACCENT_GOLD = "#EAB308";
    public static final String ACCENT_GOLD_BG = "rgba(234, 179, 8, 0.14)";
    public static final String ACCENT_GOLD_BORDER = "rgba(234, 179, 8, 0.55)";
    public static final String STATUS_OK = "#6EE7B7";

    // 3D Arena Atmosphere & Architecture
    public static final Color SKY_NIGHT = Color.rgb(11, 13, 18);
    public static final Color SKY_DAY = Color.rgb(154, 192, 222);
    public static final Color TERRAIN_BASE = Color.rgb(18, 28, 20);
    public static final Color TERRAIN_HILL = Color.rgb(24, 38, 26);

    // Playing Field (natural broadcast turf, zero neon)
    public static final Color TURF_DARK = Color.rgb(30, 74, 38);
    public static final Color TURF_LIGHT = Color.rgb(38, 88, 46);
    public static final Color TURF_APRON = Color.rgb(24, 54, 30);
    public static final Color PITCH_SQUARE = Color.rgb(46, 94, 52);
    public static final Color PITCH_CLAY = Color.rgb(152, 136, 102);

    // Concrete & Architectural Surfaces
    public static final Color CONCRETE_RISER = Color.rgb(40, 44, 52);
    public static final Color CONCRETE_UPPER = Color.rgb(52, 57, 68);
    public static final Color ARCH_SHELL = Color.rgb(208, 206, 200);
    public static final Color ARCH_TRIM = Color.rgb(32, 36, 44);
    public static final Color GRAND_STAND_ROOF = Color.rgb(126, 42, 38);
    public static final Color TENSILE_CANOPY = Color.rgb(218, 216, 210);
    public static final Color GREEN_GALLERY_TURF = Color.rgb(36, 78, 42);

    // Upholstered Sculpted Seats
    public static final Color SEAT_TAN_VIP = Color.rgb(116, 84, 58);
    public static final Color SEAT_SAGE = Color.rgb(34, 86, 56);
    public static final Color SEAT_CRIMSON = Color.rgb(118, 38, 40);
    public static final Color SEAT_CHAMPAGNE = Color.rgb(164, 158, 144);
    public static final Color SEAT_LAWN_MAT = Color.rgb(46, 102, 54);
    public static final Color SEAT_BOOKED = Color.rgb(28, 31, 38);
    public static final Color SEAT_ROW_GLOW = Color.rgb(232, 156, 46);
    public static final Color SEAT_SELECTED_GOLD = Color.rgb(248, 194, 68);
}
