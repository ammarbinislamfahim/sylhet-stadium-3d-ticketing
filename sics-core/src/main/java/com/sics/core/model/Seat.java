package com.sics.core.model;

import java.util.Objects;

/** Single selectable seat (or terraced grass spot in Green Gallery) in SICS 3D space. */
public final class Seat {
    private final long id;
    private final long matchId;
    private final long standId;
    private final String standCode;
    private final String standName;
    private final String blockLabel;
    private final String rowLabel;
    private final int seatNumber;
    private final int priceBdt;
    private final double posX;
    private final double posY;
    private final double posZ;
    private final SeatStatus status;

    public Seat(long id, long matchId, long standId, String standCode, String standName,
                String blockLabel, String rowLabel, int seatNumber, int priceBdt,
                double posX, double posY, double posZ, SeatStatus status) {
        this.id = id;
        this.matchId = matchId;
        this.standId = standId;
        this.standCode = Objects.requireNonNull(standCode, "standCode");
        this.standName = Objects.requireNonNull(standName, "standName");
        this.blockLabel = Objects.requireNonNull(blockLabel, "blockLabel");
        this.rowLabel = Objects.requireNonNull(rowLabel, "rowLabel");
        this.seatNumber = seatNumber;
        this.priceBdt = priceBdt;
        this.posX = posX;
        this.posY = posY;
        this.posZ = posZ;
        this.status = Objects.requireNonNull(status, "status");
    }

    public Seat withStatus(SeatStatus nextStatus) {
        return new Seat(id, matchId, standId, standCode, standName, blockLabel, rowLabel,
                seatNumber, priceBdt, posX, posY, posZ, nextStatus);
    }

    public long getId() { return id; }
    public long getMatchId() { return matchId; }
    public long getStandId() { return standId; }
    public String getStandCode() { return standCode; }
    public String getStandName() { return standName; }
    public String getBlockLabel() { return blockLabel; }
    public String getRowLabel() { return rowLabel; }
    public int getSeatNumber() { return seatNumber; }
    public int getPriceBdt() { return priceBdt; }
    public double getPosX() { return posX; }
    public double getPosY() { return posY; }
    public double getPosZ() { return posZ; }
    public SeatStatus getStatus() { return status; }

    public String formatPriceBdt() {
        return "৳" + String.format("%,d", priceBdt);
    }

    public String summaryLabel() {
        return standName + " • Block " + blockLabel + " • Row " + rowLabel + " • Seat " + seatNumber;
    }
}
