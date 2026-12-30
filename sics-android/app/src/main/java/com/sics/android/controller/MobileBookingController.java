package com.sics.android.controller;

import android.os.Handler;
import android.os.Looper;

import com.sics.android.model.AndroidSessionModel;
import com.sics.core.model.Booking;
import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.stadium.SeatIntelligenceEngine;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Android MVC Controller executing network/API calls and 3D seat intelligence cleanly. */
public final class MobileBookingController {

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Throwable error);
    }

    private final AndroidSessionModel model = AndroidSessionModel.getInstance();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public SeatIntelligenceEngine.SeatReport analyzeSeat(Seat seat) {
        if (seat == null) return null;
        return SeatIntelligenceEngine.analyzeSeat(seat, !model.isNightFloodlights());
    }

    public SeatIntelligenceEngine.SeatReport pickBestValueSeat(int maxBudgetBdt) {
        List<SeatIntelligenceEngine.SeatReport> ranked = SeatIntelligenceEngine.recommendBestValueSeats(
                model.getSeats(), maxBudgetBdt, !model.isNightFloodlights(), 1);
        if (ranked.isEmpty()) return null;
        SeatIntelligenceEngine.SeatReport best = ranked.get(0);
        model.setSelectedSeat(best.getSeat());
        return best;
    }

    /** Best free seat of one stand, or null when it is sold out. */
    public SeatIntelligenceEngine.SeatReport bestInStand(String standCode) {
        List<SeatIntelligenceEngine.SeatReport> ranked = SeatIntelligenceEngine.recommendBestValueSeats(
                model.seatsInStand(standCode), 0, !model.isNightFloodlights(), 1);
        return ranked.isEmpty() ? null : ranked.get(0);
    }

    public static Seat middleOf(List<Seat> seats) {
        double x = 0;
        double y = 0;
        double z = 0;
        for (Seat s : seats) {
            x += s.getPosX() / seats.size();
            y += s.getPosY() / seats.size();
            z += s.getPosZ() / seats.size();
        }
        Seat best = seats.get(0);
        double nearest = Double.MAX_VALUE;
        for (Seat s : seats) {
            double d = Math.pow(s.getPosX() - x, 2) + Math.pow(s.getPosY() - y, 2) + Math.pow(s.getPosZ() - z, 2);
            if (d < nearest) {
                nearest = d;
                best = s;
            }
        }
        return best;
    }

    public void refreshSeats(Runnable onDone, java.util.function.Consumer<String> onFailed) {
        executor.execute(() -> {
            try {
                model.refreshSeats();
                mainHandler.post(onDone);
            } catch (RuntimeException ex) {
                mainHandler.post(() -> onFailed.accept("That seat was just taken, and the seats could not be loaded again."));
            }
        });
    }

    public void close() {
        executor.shutdown();
    }

    public void connect(String serverUrl, Runnable onDone) {
        executor.execute(() -> {
            model.connect(serverUrl);
            mainHandler.post(onDone);
        });
    }

    public void selectMatch(MatchEvent match, Runnable onDone) {
        executor.execute(() -> {
            model.selectMatch(match);
            mainHandler.post(onDone);
        });
    }

    public void bookSelectedSeat(String name, String phone, Callback<Booking> callback) {
        executor.execute(() -> {
            try {
                Booking b = model.bookSelectedSeat(name, phone);
                mainHandler.post(() -> callback.onSuccess(b));
            } catch (Throwable t) {
                mainHandler.post(() -> callback.onError(t));
            }
        });
    }

    public AndroidSessionModel getModel() {
        return model;
    }
}
