package com.sics.desktop.model;

import com.sics.core.model.Booking;
import com.sics.core.model.BookingRequest;
import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatAlreadyBookedException;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandSection;
import com.sics.core.repo.InMemoryTicketingRepository;
import com.sics.server.api.TicketingHttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HttpTicketingRepositoryTest {

    private TicketingHttpServer server;
    private HttpTicketingRepository clientRepo;

    @BeforeEach
    void setUp() throws Exception {
        server = new TicketingHttpServer(InMemoryTicketingRepository.createDefault(), 0);
        server.start();
        clientRepo = new HttpTicketingRepository("http://127.0.0.1:" + server.getPort());
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void fetchesMatchesStandsSeatsAndBooksOverHttp() {
        List<MatchEvent> matches = clientRepo.listMatches();
        assertFalse(matches.isEmpty());

        long matchId = matches.get(0).getId();
        List<StandSection> stands = clientRepo.listStands(matchId);
        assertEquals(10, stands.size());

        List<Seat> seats = clientRepo.listSeats(matchId, "GREEN_GALLERY");
        assertFalse(seats.isEmpty());

        Seat available = seats.stream().filter(s -> s.getStatus() == SeatStatus.AVAILABLE).findFirst().orElseThrow();
        Booking booking = clientRepo.bookSeat(new BookingRequest(matchId, available.getId(), "Nadia Karim", "+8801611000000"));
        assertEquals(available.getPriceBdt(), booking.getPricePaidBdt());

        assertThrows(SeatAlreadyBookedException.class, () ->
                clientRepo.bookSeat(new BookingRequest(matchId, available.getId(), "Dup Buyer", "+8801611000001")));
    }
}
