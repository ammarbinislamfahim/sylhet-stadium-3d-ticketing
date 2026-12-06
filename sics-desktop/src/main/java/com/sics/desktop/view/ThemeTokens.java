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
    public static final Color SKY_NIGHT = Color.rgb(12, 16, 28);
    public static final Color SKY_DAY = Color.rgb(142, 188, 232);
    public static final Color TERRAIN_BASE = Color.rgb(22, 42, 26);
    public static final Color TERRAIN_HILL = Color.rgb(34, 68, 38);

    // Playing Field (natural broadcast turf, zero neon)
    public static final Color TURF_DARK = Color.rgb(30, 78, 39);
    public static final Color TURF_LIGHT = Color.rgb(40, 94, 48);
    public static final Color TURF_APRON = Color.rgb(26, 62, 32);
    public static final Color PITCH_SQUARE = Color.rgb(48, 100, 54);
    public static final Color PITCH_CLAY = Color.rgb(162, 144, 108);

    // Concrete & Architectural Surfaces
    public static final Color CONCRETE_RISER = Color.rgb(44, 49, 58);
    public static final Color CONCRETE_UPPER = Color.rgb(58, 64, 76);
    public static final Color ARCH_SHELL = Color.rgb(220, 218, 212);
    public static final Color ARCH_TRIM = Color.rgb(30, 35, 44);
    public static final Color GRAND_STAND_ROOF = Color.rgb(138, 48, 42);
    public static final Color TENSILE_CANOPY = Color.rgb(228, 226, 220);
    public static final Color GREEN_GALLERY_TURF = Color.rgb(40, 88, 46);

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
