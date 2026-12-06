package com.sics.core.model;

/** Supported cricket match formats hosted at Sylhet International Cricket Stadium. */
public enum MatchFormat {
    BPL_T20("BPL T20"),
    INTL_TEST("International Test"),
    INTL_ODI("International ODI"),
    INTL_T20I("International T20I");

    private final String label;

    MatchFormat(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
