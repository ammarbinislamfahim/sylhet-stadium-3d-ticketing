package com.sics.desktop.controller;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.StandSection;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.StadiumCamera;
import com.sics.core.stadium.SeatIntelligenceEngine;
import com.sics.core.text.DisplayText;
import com.sics.desktop.model.DataSourceMode;
import com.sics.desktop.model.DesktopSessionModel;
import com.sics.desktop.model.LightingMode;
import com.sics.server.db.DatabaseConfig;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Primary MVC controller between the model, the camera that moves between pictures, and the views. */
public final class MainController {

    private final DesktopSessionModel model;
    private final StadiumCamera camera;
    private final BookingController bookingController;
    private final ExecutorService ioExecutor;
    private final Consumer<Runnable> uiDispatcher;

    private Runnable onDataChanged = () -> {};
    private Runnable onSelectionChanged = () -> {};
    private Runnable onLightingChanged = () -> {};
    private boolean ballSimActive;

    public MainController(DesktopSessionModel model, StadiumCamera camera, Consumer<Runnable> uiDispatcher) {
        this.model = model;
        this.camera = camera;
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
                matchLightToStart();
                camera.flyToOverview();
                onDataChanged.run();
                onSelectionChanged.run();
            });
        });
    }

    public void selectMatchAsync(MatchEvent match) {
        ioExecutor.submit(() -> {
            model.selectMatch(match);
            uiDispatcher.accept(() -> {
                matchLightToStart();
                camera.flyToOverview();
                onDataChanged.run();
                onSelectionChanged.run();
            });
        });
    }

    /** Shows the ground in the light the match is actually played in. The person can still switch it. */
    private void matchLightToStart() {
        MatchEvent match = model.getActiveMatch();
        if (match == null) return;
        LightingMode natural = DisplayText.startsUnderLights(match)
                ? LightingMode.FLOODLIT_NIGHT : LightingMode.DAYLIGHT;
        if (model.getLightingMode() != natural) {
            model.setLightingMode(natural);
            onLightingChanged.run();
        }
    }

    /** Reloads seats after somebody else took one, keeping the match and the camera where they are. */
    public void refreshSeatsAsync() {
        ioExecutor.submit(() -> {
            model.reloadSeats();
            uiDispatcher.accept(() -> {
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
                Seat centerSeat = middleOf(standSeats);
                model.setSelectedSeat(null);
                camera.flyToBlock(centerSeat);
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

    /** A seat was clicked in the picture of its block. Clicking the chosen one again sits down in it. */
    public void clickSeat(Seat seat) {
        Seat previous = model.getSelectedSeat();
        model.setSelectedSeat(seat);
        model.setActiveStandFilter(seat.getStandCode());
        if (previous != null && previous.getId() == seat.getId()) {
            camera.flyToSeat(seat);
        } else {
            camera.flyToBlock(seat);
        }
        onSelectionChanged.run();
    }

    /** The person dragged or zoomed the picture. */
    public void cameraMoved() {
        onSelectionChanged.run();
    }

    /** Sets the light by name rather than by turn. */
    public void setLighting(LightingMode wanted) {
        if (model.getLightingMode() == wanted) return;
        model.setLightingMode(wanted);
        onLightingChanged.run();
    }

    /** Choosing on the seat plan: the camera follows only when the seat is in another block or being sat in. */
    public void pickSeatOnPlan(Seat seat) {
        if (seat == null) return;
        Seat previous = model.getSelectedSeat();
        CameraMode mode = camera.getMode();
        model.setSelectedSeat(seat);
        model.setActiveStandFilter(seat.getStandCode());
        if (mode == CameraMode.SEAT_FIRST_PERSON || mode == CameraMode.FLY_TO_SEAT) {
            camera.flyToSeat(seat);
        } else if (previous == null || !previous.getBlockLabel().equals(seat.getBlockLabel())) {
            camera.flyToBlock(seat);
        }
        onSelectionChanged.run();
    }

    /** The seat closest to the middle of a group. Halfway down the list would be the end of a row. */
    public static Seat middleOf(List<Seat> seats) {
        double x = seats.stream().mapToDouble(Seat::getPosX).average().orElse(0.0);
        double y = seats.stream().mapToDouble(Seat::getPosY).average().orElse(0.0);
        double z = seats.stream().mapToDouble(Seat::getPosZ).average().orElse(0.0);
        return seats.stream().min(Comparator.comparingDouble(s ->
                Math.pow(s.getPosX() - x, 2) + Math.pow(s.getPosY() - y, 2) + Math.pow(s.getPosZ() - z, 2)))
                .orElseThrow();
    }

    /** Turns to the middle of another block of the same stand, without choosing a seat there. */
    public void lookAtBlock(List<Seat> blockSeats) {
        if (blockSeats.isEmpty()) return;
        Seat middle = middleOf(blockSeats);
        model.setSelectedSeat(null);
        model.setActiveStandFilter(middle.getStandCode());
        camera.flyToBlock(middle);
        onSelectionChanged.run();
    }

    /** Best free view within one stand, or null when it is sold out. */
    public Seat pickBestSeatInStand(String standCode) {
        List<Seat> inStand = model.getSeats().stream().filter(s -> s.getStandCode().equals(standCode)).toList();
        List<SeatIntelligenceEngine.SeatReport> ranked = SeatIntelligenceEngine.recommendBestValueSeats(
                inStand, 0, model.getLightingMode() == LightingMode.DAYLIGHT, 1);
        if (ranked.isEmpty()) return null;
        Seat best = ranked.get(0).getSeat();
        pickSeatOnPlan(best);
        return best;
    }

    public void previewSelectedSeatIn3D() {
        Seat seat = model.getSelectedSeat();
        if (seat != null) {
            camera.flyToSeat(seat);
            onSelectionChanged.run();
        }
    }

    public void backToBlockSelection() {
        camera.backToBlockSelect();
        onSelectionChanged.run();
    }

    public void backToStadiumOverview() {
        model.setActiveStandFilter(null);
        camera.flyToOverview();
        onSelectionChanged.run();
    }

    public boolean isBallSimActive() {
        return ballSimActive;
    }

    public void toggleBallSim() {
        this.ballSimActive = !this.ballSimActive;
        // In front of a block the ball would come from behind the camera; from a seat it can be watched
        CameraMode mode = camera.getMode();
        if (ballSimActive && (mode == CameraMode.BLOCK_SELECT || mode == CameraMode.FLY_TO_BLOCK)) {
            Seat seat = model.getSelectedSeat();
            if (seat == null) {
                String block = camera.currentShot().getBlockLabel();
                seat = middleOf(model.getSeats().stream().filter(s -> s.getBlockLabel().equals(block)).toList());
            }
            camera.flyToSeat(seat);
        }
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
        if (camera.getMode() == CameraMode.SEAT_FIRST_PERSON) {
            camera.flyToSeat(best);
        } else {
            camera.flyToBlock(best);
        }
        onSelectionChanged.run();
        return top;
    }

    public DesktopSessionModel getModel() { return model; }
    public StadiumCamera getCamera() { return camera; }
    public BookingController getBookingController() { return bookingController; }

    public void shutdown() {
        bookingController.shutdown();
        ioExecutor.shutdownNow();
    }
}
