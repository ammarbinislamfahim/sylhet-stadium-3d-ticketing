package com.sics.core.model;

/** Request payload for atomic single-seat confirmation. */
public final class BookingRequest {
    private final long matchId;
    private final long seatId;
    private final String customerName;
    private final String customerPhone;

    public BookingRequest(long matchId, long seatId, String customerName, String customerPhone) {
        if (customerName == null || customerName.trim().isEmpty()) {
            throw new IllegalArgumentException("Customer name is required");
        }
        if (customerPhone == null || customerPhone.trim().isEmpty()) {
            throw new IllegalArgumentException("Customer phone is required");
        }
        this.matchId = matchId;
        this.seatId = seatId;
        this.customerName = customerName.trim();
        this.customerPhone = customerPhone.trim();
    }

    public long getMatchId() { return matchId; }
    public long getSeatId() { return seatId; }
    public String getCustomerName() { return customerName; }
    public String getCustomerPhone() { return customerPhone; }
}
