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
