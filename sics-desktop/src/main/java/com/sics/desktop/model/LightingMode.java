package com.sics.desktop.model;

/** Stadium illumination presets for 3D scene rendering. */
public enum LightingMode {
    DAYLIGHT("Daylight"),
    FLOODLIT_NIGHT("Floodlit Night");

    private final String label;

    LightingMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
