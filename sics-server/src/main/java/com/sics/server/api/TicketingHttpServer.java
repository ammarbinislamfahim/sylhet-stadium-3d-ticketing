package com.sics.server.api;

import com.sics.core.json.MinimalJson;
import com.sics.core.model.Booking;
import com.sics.core.model.BookingRequest;
import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatAlreadyBookedException;
import com.sics.core.model.StandSection;
import com.sics.core.repo.TicketingRepository;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/** Lightweight REST JSON bridge exposing MySQL JDBC ticketing operations to Desktop and Android clients. */
public final class TicketingHttpServer {

    private final TicketingRepository repository;
    private final HttpServer server;

    public TicketingHttpServer(TicketingRepository repository, int port) throws IOException {
        this.repository = repository;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.setExecutor(Executors.newFixedThreadPool(8));
        this.server.createContext("/api/", this::handleApi);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    private void handleApi(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            String query = ex.getRequestURI().getRawQuery();

            if ("OPTIONS".equalsIgnoreCase(method)) {
                sendJson(ex, 204, "");
                return;
            }

            if ("GET".equalsIgnoreCase(method) && "/api/health".equals(path)) {
                sendJson(ex, 200, MinimalJson.stringify(Map.of(
                        "status", "UP",
                        "venue", "Sylhet International Cricket Stadium"
                )));
                return;
            }

            if ("GET".equalsIgnoreCase(method) && "/api/matches".equals(path)) {
                List<Map<String, Object>> list = new ArrayList<>();
                for (MatchEvent m : repository.listMatches()) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", m.getId());
                    item.put("title", m.getTitle());
                    item.put("format", m.getFormat().name());
                    item.put("matchDateIso", m.getMatchDateIso());
                    item.put("venue", m.getVenue());
                    list.add(item);
                }
                sendJson(ex, 200, MinimalJson.stringify(list));
                return;
            }

            if ("GET".equalsIgnoreCase(method) && path.startsWith("/api/matches/")) {
                String[] parts = path.split("/");
                if (parts.length == 5 && "stands".equals(parts[4])) {
                    long matchId = parseId(parts[3]);
                    List<Map<String, Object>> list = new ArrayList<>();
                    for (StandSection st : repository.listStands(matchId)) {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("id", st.getId());
                        item.put("matchId", st.getMatchId());
                        item.put("code", st.getCode());
                        item.put("displayName", st.getDisplayName());
                        item.put("priceBdt", st.getPriceBdt());
                        item.put("compassSide", st.getCompassSide());
                        item.put("totalSeats", st.getTotalSeats());
                        item.put("availableSeats", st.getAvailableSeats());
                        list.add(item);
                    }
                    sendJson(ex, 200, MinimalJson.stringify(list));
                    return;
                }
                if (parts.length == 5 && "seats".equals(parts[4])) {
                    long matchId = parseId(parts[3]);
                    String standCode = extractQueryParam(query, "standCode");
                    List<Map<String, Object>> list = new ArrayList<>();
                    for (Seat s : repository.listSeats(matchId, standCode)) {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("id", s.getId());
                        item.put("matchId", s.getMatchId());
                        item.put("standId", s.getStandId());
                        item.put("standCode", s.getStandCode());
                        item.put("standName", s.getStandName());
                        item.put("blockLabel", s.getBlockLabel());
                        item.put("rowLabel", s.getRowLabel());
                        item.put("seatNumber", s.getSeatNumber());
                        item.put("priceBdt", s.getPriceBdt());
                        item.put("posX", s.getPosX());
                        item.put("posY", s.getPosY());
                        item.put("posZ", s.getPosZ());
                        item.put("status", s.getStatus().name());
                        list.add(item);
                    }
                    sendJson(ex, 200, MinimalJson.stringify(list));
                    return;
                }
            }

            if ("POST".equalsIgnoreCase(method) && "/api/bookings".equals(path)) {
                String body = readBody(ex.getRequestBody());
                Map<String, Object> json = MinimalJson.parseObject(body);
                if (!json.containsKey("matchId") || !json.containsKey("seatId")) {
                    sendError(ex, 400, "matchId and seatId are required");
                    return;
                }
                long matchId = ((Number) json.get("matchId")).longValue();
                long seatId = ((Number) json.get("seatId")).longValue();
                String name = json.get("customerName") != null ? String.valueOf(json.get("customerName")) : "";
                String phone = json.get("customerPhone") != null ? String.valueOf(json.get("customerPhone")) : "";
                Booking booking = repository.bookSeat(new BookingRequest(matchId, seatId, name, phone));
                Map<String, Object> resp = new LinkedHashMap<>();
                resp.put("id", booking.getId());
                resp.put("bookingRef", booking.getBookingRef());
                resp.put("matchId", booking.getMatchId());
                resp.put("seatId", booking.getSeatId());
                resp.put("customerName", booking.getCustomerName());
                resp.put("customerPhone", booking.getCustomerPhone());
                resp.put("pricePaidBdt", booking.getPricePaidBdt());
                resp.put("bookedAtIso", booking.getBookedAtIso());
                sendJson(ex, 201, MinimalJson.stringify(resp));
                return;
            }

            sendError(ex, 404, "Endpoint not found: " + path);
        } catch (SeatAlreadyBookedException conflict) {
            sendError(ex, 409, conflict.getMessage());
        } catch (IllegalArgumentException badReq) {
            int code = badReq.getMessage() != null && badReq.getMessage().startsWith("Unknown match") ? 404 : 400;
            sendError(ex, code, badReq.getMessage());
        } catch (Exception err) {
            sendError(ex, 500, "Internal error: " + err.getMessage());
        }
    }

    private static long parseId(String segment) {
        try {
            return Long.parseLong(segment);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid numeric ID: " + segment);
        }
    }

    private static String extractQueryParam(String query, String key) {
        if (query == null || query.isBlank()) return null;
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && key.equals(URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8))) {
                return URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private static String readBody(InputStream in) throws IOException {
        return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }

    private static void sendError(HttpExchange ex, int status, String message) throws IOException {
        sendJson(ex, status, MinimalJson.stringify(Map.of("error", message == null ? "Error" : message)));
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, status == 204 ? -1 : bytes.length);
        if (status != 204) {
            try (OutputStream out = ex.getResponseBody()) {
                out.write(bytes);
            }
        }
        ex.close();
    }
}
