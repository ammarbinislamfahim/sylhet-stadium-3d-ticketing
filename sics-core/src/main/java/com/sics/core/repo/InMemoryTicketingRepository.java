package com.sics.core.repo;

import com.sics.core.model.Booking;
import com.sics.core.model.BookingRequest;
import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatAlreadyBookedException;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandSection;
import com.sics.core.stadium.SeatCoordinateGenerator;
import com.sics.core.stadium.SylhetStadiumBlueprint;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/** Thread-safe in-memory repository used for unit tests and offline demo fallback. */
public final class InMemoryTicketingRepository implements TicketingRepository {

    private final Map<Long, MatchEvent> matches = new LinkedHashMap<>();
    private final Map<Long, List<StandSection>> standsByMatch = new LinkedHashMap<>();
    private final Map<Long, Map<Long, Seat>> seatsByMatch = new LinkedHashMap<>();
    private final AtomicLong bookingSeq = new AtomicLong(1000L);

    public static InMemoryTicketingRepository createDefault() {
        InMemoryTicketingRepository repo = new InMemoryTicketingRepository();
        for (MatchEvent match : SylhetStadiumBlueprint.defaultMatches()) {
            repo.matches.put(match.getId(), match);
            List<StandSection> stands = SylhetStadiumBlueprint.defaultStandsForMatch(match.getId(), match.getFormat());
            repo.standsByMatch.put(match.getId(), new ArrayList<>(stands));
            Map<Long, Seat> seatMap = new LinkedHashMap<>();
            List<Seat> generated = SeatCoordinateGenerator.generateSeatsForMatch(match.getId(), stands);
            for (int i = 0; i < generated.size(); i++) {
                Seat s = generated.get(i);
                // Seed realistic ~12% pre-booked seats deterministically for visual demo variety
                if ((i * 7 + match.getId()) % 17 == 0) {
                    s = s.withStatus(SeatStatus.BOOKED);
                }
                seatMap.put(s.getId(), s);
            }
            repo.seatsByMatch.put(match.getId(), seatMap);
        }
        return repo;
    }

    @Override
    public synchronized List<MatchEvent> listMatches() {
        return new ArrayList<>(matches.values());
    }

    @Override
    public synchronized List<StandSection> listStands(long matchId) {
        List<StandSection> base = standsByMatch.get(matchId);
        if (base == null) {
            throw new IllegalArgumentException("Unknown match id: " + matchId);
        }
        Map<Long, Seat> seatMap = seatsByMatch.get(matchId);
        List<StandSection> refreshed = new ArrayList<>(base.size());
        for (StandSection stand : base) {
            int total = 0;
            int avail = 0;
            for (Seat s : seatMap.values()) {
                if (s.getStandCode().equals(stand.getCode())) {
                    total++;
                    if (s.getStatus() == SeatStatus.AVAILABLE) {
                        avail++;
                    }
                }
            }
            refreshed.add(new StandSection(stand.getId(), matchId, stand.getCode(), stand.getDisplayName(),
                    stand.getPriceBdt(), stand.getCompassSide(), total, avail));
        }
        return refreshed;
    }

    @Override
    public synchronized List<Seat> listSeats(long matchId, String standCode) {
        Map<Long, Seat> seatMap = seatsByMatch.get(matchId);
        if (seatMap == null) {
            throw new IllegalArgumentException("Unknown match id: " + matchId);
        }
        List<Seat> result = new ArrayList<>();
        for (Seat s : seatMap.values()) {
            if (standCode == null || standCode.isEmpty() || s.getStandCode().equalsIgnoreCase(standCode)) {
                result.add(s);
            }
        }
        return result;
    }

    @Override
    public synchronized Booking bookSeat(BookingRequest request) {
        Map<Long, Seat> seatMap = seatsByMatch.get(request.getMatchId());
        if (seatMap == null) {
            throw new IllegalArgumentException("Unknown match id: " + request.getMatchId());
        }
        Seat target = seatMap.get(request.getSeatId());
        if (target == null) {
            throw new IllegalArgumentException("Unknown seat id: " + request.getSeatId());
        }
        if (target.getStatus() != SeatStatus.AVAILABLE) {
            throw new SeatAlreadyBookedException("Seat already booked: " + target.summaryLabel());
        }
        seatMap.put(target.getId(), target.withStatus(SeatStatus.BOOKED));
        long id = bookingSeq.incrementAndGet();
        String ref = "SICS-" + request.getMatchId() + "-" + id;
        return new Booking(id, ref, request.getMatchId(), target.getId(),
                request.getCustomerName(), request.getCustomerPhone(),
                target.getPriceBdt(), Instant.now().toString());
    }
}
