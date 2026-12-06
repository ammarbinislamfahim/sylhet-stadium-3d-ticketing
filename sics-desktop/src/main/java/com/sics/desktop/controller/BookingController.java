package com.sics.desktop.controller;

import com.sics.core.model.Booking;
import com.sics.desktop.model.DesktopSessionModel;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Executes seat booking requests off the UI thread while dispatching results back safely. */
public final class BookingController {

    private final DesktopSessionModel model;
    private final ExecutorService executor;
    private final Consumer<Runnable> uiDispatcher;

    public BookingController(DesktopSessionModel model, Consumer<Runnable> uiDispatcher) {
        this.model = model;
        this.uiDispatcher = uiDispatcher;
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "sics-booking-worker");
            t.setDaemon(true);
            return t;
        });
    }

    public void bookSelectedSeatAsync(String customerName, String customerPhone,
                                      Consumer<Booking> onSuccess, Consumer<Throwable> onError) {
        executor.submit(() -> {
            try {
                Booking booking = model.bookSelectedSeat(customerName, customerPhone);
                uiDispatcher.accept(() -> onSuccess.accept(booking));
            } catch (Throwable ex) {
                uiDispatcher.accept(() -> onError.accept(ex));
            }
        });
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}
