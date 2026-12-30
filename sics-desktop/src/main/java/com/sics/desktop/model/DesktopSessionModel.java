package com.sics.desktop.model;

import com.sics.core.model.Booking;
import com.sics.core.model.BookingRequest;
import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandSection;
import com.sics.core.repo.InMemoryTicketingRepository;
import com.sics.core.repo.TicketingRepository;
import com.sics.server.db.DatabaseConfig;
import com.sics.server.db.JdbcTicketingRepository;
import com.sics.server.db.MySqlConnectionFactory;
import com.sics.server.db.SchemaBootstrapper;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Desktop MVC Model holding active venue/match/seat state, selected seat pricing, and connection mode. */
public final class DesktopSessionModel {

    private TicketingRepository repository;
    private DataSourceMode activeMode = DataSourceMode.OFFLINE_DEMO;
    private String connectionStatusText = "Offline Demo Mode";
    private LightingMode lightingMode = LightingMode.FLOODLIT_NIGHT;

    private List<MatchEvent> matches = Collections.emptyList();
    private MatchEvent activeMatch;
    private List<StandSection> stands = Collections.emptyList();
    private List<Seat> seats = Collections.emptyList();
    private String activeStandFilter;
    private Seat hoveredSeat;
    private Seat selectedSeat;

    public void connect(DataSourceMode requestedMode, DatabaseConfig config) {
        if (requestedMode == DataSourceMode.DIRECT_JDBC) {
            try {
                MySqlConnectionFactory factory = new MySqlConnectionFactory(config);
                try (Connection conn = factory.openConnection()) {
                    SchemaBootstrapper.ensureInitialized(conn);
                }
                this.repository = new JdbcTicketingRepository(factory);
                this.activeMode = DataSourceMode.DIRECT_JDBC;
                this.connectionStatusText = "Connected: MySQL JDBC";
                loadInitialMatch();
                return;
            } catch (Exception ex) {
                fallbackToOffline("Offline Demo · MySQL not connected");
                return;
            }
        }

        if (requestedMode == DataSourceMode.SERVER_SYNC) {
            try {
                HttpTicketingRepository http = new HttpTicketingRepository(config.getServerUrl());
                http.checkHealth();
                this.repository = http;
                this.activeMode = DataSourceMode.SERVER_SYNC;
                this.connectionStatusText = "Server Sync · Live";
                loadInitialMatch();
                return;
            } catch (Exception ex) {
                fallbackToOffline("Offline Demo · Server not connected");
                return;
            }
        }

        fallbackToOffline("Offline Demo");
    }

    private void fallbackToOffline(String status) {
        this.repository = InMemoryTicketingRepository.createDefault();
        this.activeMode = DataSourceMode.OFFLINE_DEMO;
        this.connectionStatusText = status;
        loadInitialMatch();
    }

    private void loadInitialMatch() {
        this.matches = new ArrayList<>(repository.listMatches());
        if (!matches.isEmpty()) {
            selectMatch(matches.get(0));
        }
    }

    public void selectMatch(MatchEvent match) {
        this.activeMatch = match;
        this.hoveredSeat = null;
        this.selectedSeat = null;
        this.activeStandFilter = null;
        this.stands = new ArrayList<>(repository.listStands(match.getId()));
        this.seats = new ArrayList<>(repository.listSeats(match.getId(), null));
    }

    /** Fetches the active match's seats again. A chosen seat that is no longer free is let go. */
    public void reloadSeats() {
        if (activeMatch == null) return;
        this.stands = new ArrayList<>(repository.listStands(activeMatch.getId()));
        this.seats = new ArrayList<>(repository.listSeats(activeMatch.getId(), null));
        this.hoveredSeat = null;
        if (selectedSeat != null) {
            long id = selectedSeat.getId();
            this.selectedSeat = seats.stream()
                    .filter(s -> s.getId() == id && s.getStatus() == SeatStatus.AVAILABLE)
                    .findFirst().orElse(null);
        }
    }

    public Booking bookSelectedSeat(String customerName, String customerPhone) {
        if (activeMatch == null || selectedSeat == null) {
            throw new IllegalStateException("No seat selected");
        }
        Booking booking = repository.bookSeat(
                new BookingRequest(activeMatch.getId(), selectedSeat.getId(), customerName, customerPhone));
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

    public DataSourceMode getActiveMode() { return activeMode; }
    public String getConnectionStatusText() { return connectionStatusText; }
    public LightingMode getLightingMode() { return lightingMode; }
    public void setLightingMode(LightingMode lightingMode) { this.lightingMode = lightingMode; }
    public List<MatchEvent> getMatches() { return Collections.unmodifiableList(matches); }
    public MatchEvent getActiveMatch() { return activeMatch; }
    public List<StandSection> getStands() { return Collections.unmodifiableList(stands); }
    public List<Seat> getSeats() { return Collections.unmodifiableList(seats); }
    public String getActiveStandFilter() { return activeStandFilter; }
    public void setActiveStandFilter(String activeStandFilter) { this.activeStandFilter = activeStandFilter; }
    public Seat getHoveredSeat() { return hoveredSeat; }
    public void setHoveredSeat(Seat hoveredSeat) { this.hoveredSeat = hoveredSeat; }
    public Seat getSelectedSeat() { return selectedSeat; }
    public void setSelectedSeat(Seat selectedSeat) { this.selectedSeat = selectedSeat; }
}
