package com.sics.core.model;

import java.util.Objects;

/** Stadium stand / gallery pricing section for a specific match. */
public final class StandSection {
    private final long id;
    private final long matchId;
    private final String code;
    private final String displayName;
    private final int priceBdt;
    private final String compassSide;
    private final int totalSeats;
    private final int availableSeats;

    public StandSection(long id, long matchId, String code, String displayName,
                        int priceBdt, String compassSide, int totalSeats, int availableSeats) {
        this.id = id;
        this.matchId = matchId;
        this.code = Objects.requireNonNull(code, "code");
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.priceBdt = priceBdt;
        this.compassSide = Objects.requireNonNull(compassSide, "compassSide");
        this.totalSeats = totalSeats;
        this.availableSeats = availableSeats;
    }

    public long getId() { return id; }
    public long getMatchId() { return matchId; }
    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
    public int getPriceBdt() { return priceBdt; }
    public String getCompassSide() { return compassSide; }
    public int getTotalSeats() { return totalSeats; }
    public int getAvailableSeats() { return availableSeats; }
}
