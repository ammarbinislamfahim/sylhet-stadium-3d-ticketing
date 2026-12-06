package com.sics.desktop.model;

import com.sics.core.json.MinimalJson;
import com.sics.core.model.Booking;
import com.sics.core.model.BookingRequest;
import com.sics.core.model.MatchEvent;
import com.sics.core.model.MatchFormat;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatAlreadyBookedException;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandSection;
import com.sics.core.repo.TicketingRepository;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** HTTP REST client implementing TicketingRepository for syncing with sics-server. */
public final class HttpTicketingRepository implements TicketingRepository {

    private final String baseUrl;
    private final HttpClient client;

    public HttpTicketingRepository(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }

    public void checkHealth() {
        getJson("/api/health");
    }

    @Override
    public List<MatchEvent> listMatches() {
        List<Object> arr = MinimalJson.parseArray(getJson("/api/matches"));
        List<MatchEvent> result = new ArrayList<>(arr.size());
        for (Object item : arr) {
            @SuppressWarnings("unchecked")
            Map<String, Object> m = (Map<String, Object>) item;
            result.add(new MatchEvent(
                    ((Number) m.get("id")).longValue(),
                    String.valueOf(m.get("title")),
                    MatchFormat.valueOf(String.valueOf(m.get("format"))),
                    String.valueOf(m.get("matchDateIso")),
                    String.valueOf(m.get("venue"))
            ));
        }
        return result;
    }

    @Override
    public List<StandSection> listStands(long matchId) {
        List<Object> arr = MinimalJson.parseArray(getJson("/api/matches/" + matchId + "/stands"));
        List<StandSection> result = new ArrayList<>(arr.size());
        for (Object item : arr) {
            @SuppressWarnings("unchecked")
            Map<String, Object> m = (Map<String, Object>) item;
            result.add(new StandSection(
                    ((Number) m.get("id")).longValue(),
                    ((Number) m.get("matchId")).longValue(),
                    String.valueOf(m.get("code")),
                    String.valueOf(m.get("displayName")),
                    ((Number) m.get("priceBdt")).intValue(),
                    String.valueOf(m.get("compassSide")),
                    ((Number) m.get("totalSeats")).intValue(),
                    ((Number) m.get("availableSeats")).intValue()
            ));
        }
        return result;
    }

    @Override
    public List<Seat> listSeats(long matchId, String standCode) {
        String path = "/api/matches/" + matchId + "/seats";
        if (standCode != null && !standCode.isBlank()) {
            path += "?standCode=" + URLEncoder.encode(standCode, StandardCharsets.UTF_8);
        }
        List<Object> arr = MinimalJson.parseArray(getJson(path));
        List<Seat> result = new ArrayList<>(arr.size());
        for (Object item : arr) {
            @SuppressWarnings("unchecked")
            Map<String, Object> m = (Map<String, Object>) item;
            result.add(new Seat(
                    ((Number) m.get("id")).longValue(),
                    ((Number) m.get("matchId")).longValue(),
                    ((Number) m.get("standId")).longValue(),
                    String.valueOf(m.get("standCode")),
                    String.valueOf(m.get("standName")),
                    String.valueOf(m.get("blockLabel")),
                    String.valueOf(m.get("rowLabel")),
                    ((Number) m.get("seatNumber")).intValue(),
                    ((Number) m.get("priceBdt")).intValue(),
                    ((Number) m.get("posX")).doubleValue(),
                    ((Number) m.get("posY")).doubleValue(),
                    ((Number) m.get("posZ")).doubleValue(),
                    SeatStatus.valueOf(String.valueOf(m.get("status")))
            ));
        }
        return result;
    }

    @Override
    public Booking bookSeat(BookingRequest request) {
        try {
            String body = MinimalJson.stringify(Map.of(
                    "matchId", request.getMatchId(),
                    "seatId", request.getSeatId(),
                    "customerName", request.getCustomerName(),
                    "customerPhone", request.getCustomerPhone()
            ));
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/api/bookings"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 409) {
                Map<String, Object> err = MinimalJson.parseObject(resp.body());
                throw new SeatAlreadyBookedException(String.valueOf(err.getOrDefault("error", "Seat already booked")));
            }
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new RuntimeException("HTTP " + resp.statusCode() + ": " + resp.body());
            }
            Map<String, Object> m = MinimalJson.parseObject(resp.body());
            return new Booking(
                    ((Number) m.get("id")).longValue(),
                    String.valueOf(m.get("bookingRef")),
                    ((Number) m.get("matchId")).longValue(),
                    ((Number) m.get("seatId")).longValue(),
                    String.valueOf(m.get("customerName")),
                    String.valueOf(m.get("customerPhone")),
                    ((Number) m.get("pricePaidBdt")).intValue(),
                    String.valueOf(m.get("bookedAtIso"))
            );
        } catch (SeatAlreadyBookedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new RuntimeException("Booking request failed: " + ex.getMessage(), ex);
        }
    }

    private String getJson(String path) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(4))
                    .GET()
                    .build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new RuntimeException("HTTP " + resp.statusCode() + " from " + path);
            }
            return resp.body();
        } catch (Exception ex) {
            throw new RuntimeException("HTTP request failed (" + path + "): " + ex.getMessage(), ex);
        }
    }
}
