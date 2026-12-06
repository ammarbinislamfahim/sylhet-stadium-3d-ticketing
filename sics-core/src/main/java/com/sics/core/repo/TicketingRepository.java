package com.sics.core.repo;

import com.sics.core.model.Booking;
import com.sics.core.model.BookingRequest;
import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.StandSection;

import java.util.List;

/** Shared persistence contract implemented by MySQL JDBC, HTTP REST, and In-Memory repositories. */
public interface TicketingRepository {
    List<MatchEvent> listMatches();
    List<StandSection> listStands(long matchId);
    List<Seat> listSeats(long matchId, String standCode);
    Booking bookSeat(BookingRequest request);
}
