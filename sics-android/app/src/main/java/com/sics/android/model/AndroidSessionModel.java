package com.sics.android.model;

import com.sics.core.model.Booking;
import com.sics.core.model.BookingRequest;
import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandSection;
import com.sics.core.repo.InMemoryTicketingRepository;
import com.sics.core.repo.TicketingRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Shared Android MVC Model keeping live match, stands, seats, and server connection state. */
public final class AndroidSessionModel {

    private static final AndroidSessionModel INSTANCE = new AndroidSessionModel();

    private String serverUrl = "http://10.0.2.2:8080";
    private String statusText = "Offline Demo Mode";
    private boolean online = false;
    private boolean nightFloodlights = false;

    private TicketingRepository repository = InMemoryTicketingRepository.createDefault();
    private List<MatchEvent> matches = Collections.emptyList();
    private MatchEvent activeMatch;
    private List<StandSection> stands = Collections.emptyList();
    private List<Seat> seats = Collections.emptyList();
    private Seat selectedSeat;

    private AndroidSessionModel() {
    }

    public static AndroidSessionModel getInstance() {
        return INSTANCE;
    }

    public synchronized void connect(String targetServerUrl) {
        if (targetServerUrl != null && !targetServerUrl.trim().isEmpty()) {
            this.serverUrl = targetServerUrl.trim();
        }
        try {
            RemoteApiClient remote = new RemoteApiClient(this.serverUrl);
            remote.checkHealth();
            this.repository = remote;
            this.online = true;
            this.statusText = "Connected to Server (" + this.serverUrl + ")";
        } catch (Exception ex) {
            this.repository = InMemoryTicketingRepository.createDefault();
            this.online = false;
            this.statusText = "Offline Demo (server unreachable)";
        }
        this.matches = new ArrayList<>(repository.listMatches());
        if (!matches.isEmpty()) {
            selectMatch(matches.get(0));
        }
    }

    public synchronized void selectMatch(MatchEvent match) {
        this.activeMatch = match;
        this.selectedSeat = null;
        this.stands = new ArrayList<>(repository.listStands(match.getId()));
        this.seats = new ArrayList<>(repository.listSeats(match.getId(), null));
    }

    public synchronized Booking bookSelectedSeat(String name, String phone) {
        if (activeMatch == null || selectedSeat == null) {
            throw new IllegalStateException("Select a seat first");
        }
        Booking booking = repository.bookSeat(
                new BookingRequest(activeMatch.getId(), selectedSeat.getId(), name, phone));
        Seat updated = selectedSeat.withStatus(SeatStatus.BOOKED);
        this.selectedSeat = updated;
        for (int i = 0; i < seats.size(); i++) {
            if (seats.get(i).getId() == updated.getId()) {
                seats.set(i, updated);
                break;
            }
        }
        this.stands = new ArrayList<>(repository.listStands(activeMatch.getId()));
        return booking;
    }

    public synchronized Seat findFirstAvailableInStand(String standCode) {
        for (Seat s : seats) {
            if (s.getStandCode().equals(standCode) && s.getStatus() == SeatStatus.AVAILABLE) {
                return s;
            }
        }
        for (Seat s : seats) {
            if (s.getStandCode().equals(standCode)) {
                return s;
            }
        }
        return null;
    }

    public synchronized String getServerUrl() { return serverUrl; }
    public synchronized String getStatusText() { return statusText; }
    public synchronized boolean isOnline() { return online; }
    public synchronized boolean isNightFloodlights() { return nightFloodlights; }
    public synchronized void setNightFloodlights(boolean nightFloodlights) { this.nightFloodlights = nightFloodlights; }
    public synchronized List<MatchEvent> getMatches() { return new ArrayList<>(matches); }
    public synchronized MatchEvent getActiveMatch() { return activeMatch; }
    public synchronized List<StandSection> getStands() { return new ArrayList<>(stands); }
    public synchronized List<Seat> getSeats() { return new ArrayList<>(seats); }
    public synchronized Seat getSelectedSeat() { return selectedSeat; }
    public synchronized void setSelectedSeat(Seat selectedSeat) { this.selectedSeat = selectedSeat; }
}
