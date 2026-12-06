package com.sics.desktop.controller;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandSection;
import com.sics.desktop.model.DataSourceMode;
import com.sics.desktop.model.DesktopSessionModel;
import com.sics.desktop.model.LightingMode;
import com.sics.server.db.DatabaseConfig;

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
            Seat firstAvail = model.getSeats().stream()
                    .filter(s -> s.getStandCode().equals(stand.getCode()) && s.getStatus() == SeatStatus.AVAILABLE)
                    .findFirst()
                    .orElse(model.getSeats().stream()
                            .filter(s -> s.getStandCode().equals(stand.getCode()))
                            .findFirst().orElse(null));
            if (firstAvail != null) {
                selectSeat(firstAvail);
                return;
            }
        }
        onSelectionChanged.run();
    }

    public void hoverSeat(Seat seat) {
        model.setHoveredSeat(seat);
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

    public DesktopSessionModel getModel() { return model; }
    public CameraRigController getCameraRig() { return cameraRig; }
    public BookingController getBookingController() { return bookingController; }

    public void shutdown() {
        bookingController.shutdown();
        ioExecutor.shutdownNow();
    }
}
