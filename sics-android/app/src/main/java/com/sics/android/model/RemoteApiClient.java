package com.sics.android.model;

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

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Android-compatible HTTP REST client talking to sics-server (MySQL JDBC bridge). */
public final class RemoteApiClient implements TicketingRepository {

    private final String baseUrl;

    public RemoteApiClient(String baseUrl) {
        String trimmed = baseUrl == null ? "http://10.0.2.2:8080" : baseUrl.trim();
        this.baseUrl = trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    public void checkHealth() {
        request("GET", "/api/health", null);
    }

    @Override
    public List<MatchEvent> listMatches() {
        List<Object> arr = MinimalJson.parseArray(request("GET", "/api/matches", null));
        List<MatchEvent> list = new ArrayList<>(arr.size());
        for (Object item : arr) {
            @SuppressWarnings("unchecked")
            Map<String, Object> m = (Map<String, Object>) item;
            list.add(new MatchEvent(
                    ((Number) m.get("id")).longValue(),
                    String.valueOf(m.get("title")),
                    MatchFormat.valueOf(String.valueOf(m.get("format"))),
                    String.valueOf(m.get("matchDateIso")),
                    String.valueOf(m.get("venue"))
            ));
        }
        return list;
    }

    @Override
    public List<StandSection> listStands(long matchId) {
        List<Object> arr = MinimalJson.parseArray(request("GET", "/api/matches/" + matchId + "/stands", null));
        List<StandSection> list = new ArrayList<>(arr.size());
        for (Object item : arr) {
            @SuppressWarnings("unchecked")
            Map<String, Object> m = (Map<String, Object>) item;
            list.add(new StandSection(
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
        return list;
    }

    @Override
    public List<Seat> listSeats(long matchId, String standCode) {
        String path = "/api/matches/" + matchId + "/seats";
        if (standCode != null && !standCode.isEmpty()) {
            path += "?standCode=" + URLEncoder.encode(standCode, StandardCharsets.UTF_8);
        }
        List<Object> arr = MinimalJson.parseArray(request("GET", path, null));
        List<Seat> list = new ArrayList<>(arr.size());
        for (Object item : arr) {
            @SuppressWarnings("unchecked")
            Map<String, Object> m = (Map<String, Object>) item;
            list.add(new Seat(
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
        return list;
    }

    @Override
    public Booking bookSeat(BookingRequest req) {
        String payload = MinimalJson.stringify(Map.of(
                "matchId", req.getMatchId(),
                "seatId", req.getSeatId(),
                "customerName", req.getCustomerName(),
                "customerPhone", req.getCustomerPhone()
        ));
        String resp = request("POST", "/api/bookings", payload);
        Map<String, Object> m = MinimalJson.parseObject(resp);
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
    }

    private String request(String method, String path, String body) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(baseUrl + path);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(3000);
            conn.setReadTimeout(4500);
            if (body != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                try (OutputStream out = conn.getOutputStream()) {
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = conn.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            String respText = readAll(stream);
            if (code == 409) {
                Map<String, Object> err = MinimalJson.parseObject(respText);
                throw new SeatAlreadyBookedException(String.valueOf(err.getOrDefault("error", "Seat already booked")));
            }
            if (code < 200 || code >= 300) {
                throw new RuntimeException("HTTP " + code + ": " + respText);
            }
            return respText;
        } catch (SeatAlreadyBookedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new RuntimeException("Network error: " + ex.getMessage(), ex);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readAll(InputStream stream) throws Exception {
        if (stream == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }
}
