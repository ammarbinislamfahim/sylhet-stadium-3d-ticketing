package com.sics.server.api;

import com.sics.core.json.MinimalJson;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.repo.InMemoryTicketingRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TicketingHttpServerTest {

    private TicketingHttpServer server;
    private HttpClient client;
    private String baseUrl;
    private InMemoryTicketingRepository repo;

    @BeforeEach
    void setUp() throws Exception {
        repo = InMemoryTicketingRepository.createDefault();
        server = new TicketingHttpServer(repo, 0);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getPort();
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void servesMatchesStandsSeatsAndEnforcesAtomicBookingConflict() throws Exception {
        HttpResponse<String> health = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, health.statusCode());

        HttpResponse<String> matchesResp = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/matches")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, matchesResp.statusCode());
        List<Object> matches = MinimalJson.parseArray(matchesResp.body());
        assertFalse(matches.isEmpty());

        HttpResponse<String> standsResp = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/matches/1/stands")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, standsResp.statusCode());
        assertTrue(standsResp.body().contains("GRAND_STAND_UPPER_EAST"));

        Seat available = repo.listSeats(1L, "GRAND_STAND_UPPER_EAST").stream()
                .filter(s -> s.getStatus() == SeatStatus.AVAILABLE)
                .findFirst().orElseThrow();

        String payload = MinimalJson.stringify(Map.of(
                "matchId", 1L,
                "seatId", available.getId(),
                "customerName", "Farhan Ahmed",
                "customerPhone", "+8801712345678"
        ));

        HttpResponse<String> firstBook = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/bookings"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payload)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, firstBook.statusCode());
        Map<String, Object> bookedJson = MinimalJson.parseObject(firstBook.body());
        assertEquals(2000L, ((Number) bookedJson.get("pricePaidBdt")).longValue());

        HttpResponse<String> duplicateBook = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/bookings"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payload)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(409, duplicateBook.statusCode());

        HttpResponse<String> badJson = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/bookings"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{not valid")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, badJson.statusCode());

        HttpResponse<String> missingMatch = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/matches/999/stands")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(404, missingMatch.statusCode());
    }
}
