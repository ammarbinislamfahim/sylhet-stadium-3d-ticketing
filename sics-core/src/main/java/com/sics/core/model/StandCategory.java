package com.sics.core.model;

/** Official SICS stand categories with BPL and International reference ticket pricing (BDT). */
public enum StandCategory {
    GRAND_STAND_UPPER_EAST("Grand Stand (Upper East)", "North", 2000, 1000),
    GRAND_STAND_UPPER_WEST("Grand Stand (Upper West)", "North", 2000, 1000),
    GRAND_STAND_LOWER_EAST("Grand Stand (Lower East)", "North", 2000, 1000),
    GRAND_STAND_LOWER_WEST("Grand Stand (Lower West)", "North", 2000, 1000),
    CLUB_HOUSE_ZERO_WASTE("Club House (Zero Waste Zone)", "South-East", 600, 300),
    CLUB_HOUSE_UPPER("Club House (Upper Zone)", "South-East", 500, 300),
    SHAHEED_ABU_SAYED("Shaheed Abu Sayed Stand", "East", 250, 200),
    SHAHEED_TURAB("Shaheed Turab Stand", "North-East", 200, 150),
    WESTERN_GALLERY("Western Gallery", "South-West", 200, 100),
    GREEN_GALLERY("Green Gallery (Green Hill Area)", "North-West", 200, 100);

    private final String displayName;
    private final String compassSide;
    private final int bplPriceBdt;
    private final int intlPriceBdt;

    StandCategory(String displayName, String compassSide, int bplPriceBdt, int intlPriceBdt) {
        this.displayName = displayName;
        this.compassSide = compassSide;
        this.bplPriceBdt = bplPriceBdt;
        this.intlPriceBdt = intlPriceBdt;
    }

    public String getDisplayName() { return displayName; }
    public String getCompassSide() { return compassSide; }
    public int getBplPriceBdt() { return bplPriceBdt; }
    public int getIntlPriceBdt() { return intlPriceBdt; }

    public int priceForFormat(MatchFormat format) {
        return format == MatchFormat.BPL_T20 ? bplPriceBdt : intlPriceBdt;
    }
}
