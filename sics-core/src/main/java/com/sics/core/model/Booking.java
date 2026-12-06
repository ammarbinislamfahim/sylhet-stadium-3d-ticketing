package com.sics.core.model;

import java.util.Objects;

/** Confirmed single-seat ticket booking stored in MySQL. */
public final class Booking {
    private final long id;
    private final String bookingRef;
    private final long matchId;
    private final long seatId;
    private final String customerName;
    private final String customerPhone;
    private final int pricePaidBdt;
    private final String bookedAtIso;

    public Booking(long id, String bookingRef, long matchId, long seatId,
                   String customerName, String customerPhone, int pricePaidBdt, String bookedAtIso) {
        this.id = id;
        this.bookingRef = Objects.requireNonNull(bookingRef, "bookingRef");
        this.matchId = matchId;
        this.seatId = seatId;
        this.customerName = Objects.requireNonNull(customerName, "customerName");
        this.customerPhone = Objects.requireNonNull(customerPhone, "customerPhone");
        this.pricePaidBdt = pricePaidBdt;
        this.bookedAtIso = Objects.requireNonNull(bookedAtIso, "bookedAtIso");
    }

    public long getId() { return id; }
    public String getBookingRef() { return bookingRef; }
    public long getMatchId() { return matchId; }
    public long getSeatId() { return seatId; }
    public String getCustomerName() { return customerName; }
    public String getCustomerPhone() { return customerPhone; }
    public int getPricePaidBdt() { return pricePaidBdt; }
    public String getBookedAtIso() { return bookedAtIso; }
}
