package com.sics.core.repo;

import com.sics.core.model.Booking;
import com.sics.core.model.BookingRequest;
import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatAlreadyBookedException;
import com.sics.core.model.SeatStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryTicketingRepositoryTest {

    @Test
    void seedsMatchesAndPreventsDoubleBooking() {
        InMemoryTicketingRepository repo = InMemoryTicketingRepository.createDefault();
        List<MatchEvent> matches = repo.listMatches();
        assertTrue(matches.size() >= 2);

        long matchId = matches.get(0).getId();
        List<Seat> seats = repo.listSeats(matchId, null);
        assertFalse(seats.isEmpty());

        Seat target = seats.stream()
                .filter(s -> s.getStatus() == SeatStatus.AVAILABLE)
                .findFirst().orElseThrow();

        Booking booking = repo.bookSeat(new BookingRequest(matchId, target.getId(), "Ayesha Rahman", "+8801711000000"));
        assertEquals(target.getPriceBdt(), booking.getPricePaidBdt());
        assertTrue(booking.getBookingRef().startsWith("SICS-"));

        Seat updated = repo.listSeats(matchId, target.getStandCode()).stream()
                .filter(s -> s.getId() == target.getId())
                .findFirst().orElseThrow();
        assertEquals(SeatStatus.BOOKED, updated.getStatus());

        assertThrows(SeatAlreadyBookedException.class, () ->
                repo.bookSeat(new BookingRequest(matchId, target.getId(), "Second Buyer", "+8801811000000")));
    }
}
