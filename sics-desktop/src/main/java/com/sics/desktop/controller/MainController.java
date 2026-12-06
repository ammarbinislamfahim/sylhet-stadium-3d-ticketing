package com.sics.desktop.controller;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.StandSection;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.SeatIntelligenceEngine;
import com.sics.desktop.model.DataSourceMode;
import com.sics.desktop.model.DesktopSessionModel;
import com.sics.desktop.model.LightingMode;
import com.sics.server.db.DatabaseConfig;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Primary MVC controller coordinating Model state, CameraRigController, and View callbacks. */
public final class MainController {

    private final DesktopSessionModel model;
    private final CameraRigController cameraRig;
    private final BookingController bookingController;
    private final ExecutorService ioExecutor;
    private final Consumer<Runnable> uiDispatcher;

    private Runnable onDataChanged = () -> {};
    private Runnable onSelectionChanged = () -> {};
    private Runnable onLightingChanged = () -> {};
    private boolean ballSimActive;

    public MainController(DesktopSessionModel model, CameraRigController cameraRig, Consumer<Runnable> uiDispatcher) {
        this.model = model;
        this.cameraRig = cameraRig;
        this.uiDispatcher = uiDispatcher;
        this.bookingController = new BookingController(model, uiDispatcher);
        this.ioExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "sics-io-worker");
            t.setDaemon(true);
            return t;
        });
    }

    public void setOnDataChanged(Runnable onDataChanged) { this.onDataChanged = onDataChanged; }
    public void setOnSelectionChanged(Runnable onSelectionChanged) { this.onSelectionChanged = onSelectionChanged; }
    public void setOnLightingChanged(Runnable onLightingChanged) { this.onLightingChanged = onLightingChanged; }

    public void connectAsync(DataSourceMode mode, DatabaseConfig config) {
        ioExecutor.submit(() -> {
            model.connect(mode, config);
            uiDispatcher.accept(() -> {
                cameraRig.flyToOverview();
                onDataChanged.run();
                onSelectionChanged.run();
            });
        });
    }

    public void selectMatchAsync(MatchEvent match) {
        ioExecutor.submit(() -> {
            model.selectMatch(match);
            uiDispatcher.accept(() -> {
                cameraRig.flyToOverview();
                onDataChanged.run();
                onSelectionChanged.run();
            });
        });
    }

    public void focusStand(StandSection stand) {
        model.setActiveStandFilter(stand == null ? null : stand.getCode());
        if (stand != null) {
            List<Seat> standSeats = model.getSeats().stream()
                    .filter(s -> s.getStandCode().equals(stand.getCode()))
                    .toList();
            if (!standSeats.isEmpty()) {
                Seat centerSeat = standSeats.get(standSeats.size() / 2);
                model.setSelectedSeat(null);
                cameraRig.flyToBlock(centerSeat);
                onSelectionChanged.run();
                return;
            }
        }
        onSelectionChanged.run();
    }

    public void hoverSeat(Seat seat) {
        model.setHoveredSeat(seat);
        onSelectionChanged.run();
    }

    /**
     * From OVERVIEW: clicking a seat smoothly flies into BLOCK_SELECT (comfortable distance to pick any seat).
     * From BLOCK_SELECT: clicking a seat selects & highlights it; clicking the same seat again (or "3D View")
     * flies into the video's first-person seat sightline.
     */
    public void clickSeatIn3D(Seat seat) {
        if (seat == null) return;
        CameraMode mode = cameraRig.getMode();
        if (mode == CameraMode.OVERVIEW || mode == CameraMode.FLY_TO_OVERVIEW) {
            model.setSelectedSeat(seat);
            model.setActiveStandFilter(seat.getStandCode());
            cameraRig.flyToBlock(seat);
        } else if (mode == CameraMode.BLOCK_SELECT || mode == CameraMode.FLY_TO_BLOCK) {
            Seat previous = model.getSelectedSeat();
            model.setSelectedSeat(seat);
            if (previous != null && previous.getId() == seat.getId()) {
                cameraRig.flyToSeat(seat);
            }
        } else {
            model.setSelectedSeat(seat);
            cameraRig.flyToSeat(seat);
        }
        onSelectionChanged.run();
    }

    public void previewSelectedSeatIn3D() {
        Seat seat = model.getSelectedSeat();
        if (seat != null) {
            cameraRig.flyToSeat(seat);
            onSelectionChanged.run();
        }
    }

    public void backToBlockSelection() {
        cameraRig.backToBlockSelect();
        onSelectionChanged.run();
    }

    public void selectSeat(Seat seat) {
        model.setSelectedSeat(seat);
        if (seat != null) {
            cameraRig.flyToSeat(seat);
        }
        onSelectionChanged.run();
    }

    public void backToStadiumOverview() {
        model.setActiveStandFilter(null);
        cameraRig.flyToOverview();
        onSelectionChanged.run();
    }

    public void toggleLightingMode() {
        LightingMode next = model.getLightingMode() == LightingMode.DAYLIGHT
                ? LightingMode.FLOODLIT_NIGHT
                : LightingMode.DAYLIGHT;
        model.setLightingMode(next);
        onLightingChanged.run();
    }

    public boolean isBallSimActive() {
        return ballSimActive;
    }

    public void toggleBallSim() {
        this.ballSimActive = !this.ballSimActive;
        onSelectionChanged.run();
    }

    public SeatIntelligenceEngine.SeatReport analyzeSeat(Seat seat) {
        if (seat == null) return null;
        return SeatIntelligenceEngine.analyzeSeat(seat, model.getLightingMode() == LightingMode.DAYLIGHT);
    }

    /** Recommends and focuses the Pareto-optimal available seat within maxBudgetBdt (<= 0 for unrestricted). */
    public SeatIntelligenceEngine.SeatReport recommendAndFocusBestSeat(int maxBudgetBdt) {
        boolean isDay = model.getLightingMode() == LightingMode.DAYLIGHT;
        List<SeatIntelligenceEngine.SeatReport> ranked =
                SeatIntelligenceEngine.recommendBestValueSeats(model.getSeats(), maxBudgetBdt, isDay, 1);
        if (ranked.isEmpty()) {
            return null;
        }
        SeatIntelligenceEngine.SeatReport top = ranked.get(0);
        Seat best = top.getSeat();
        model.setActiveStandFilter(best.getStandCode());
        model.setSelectedSeat(best);
        if (cameraRig.getMode() == CameraMode.SEAT_FIRST_PERSON) {
            cameraRig.flyToSeat(best);
        } else {
            cameraRig.flyToBlock(best);
        }
        onSelectionChanged.run();
        return top;
    }

    public DesktopSessionModel getModel() { return model; }
    public CameraRigController getCameraRig() { return cameraRig; }
    public BookingController getBookingController() { return bookingController; }

    public void shutdown() {
        bookingController.shutdown();
        ioExecutor.shutdownNow();
    }
}
