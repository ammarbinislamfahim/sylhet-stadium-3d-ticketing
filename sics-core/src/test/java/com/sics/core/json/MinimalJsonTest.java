package com.sics.core.json;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MinimalJsonTest {

    @Test
    void roundTripsNestedObjectsArraysNumbersBooleansAndUnicode() {
        Map<String, Object> payload = Map.of(
                "venue", "Sylhet International Cricket Stadium",
                "priceLabel", "৳2,000",
                "note", "Line1\nLine2 \"quoted\" \\ slash",
                "available", true,
                "count", 42,
                "coordX", -12.5,
                "tags", List.of("Grand Stand", "North End")
        );

        String json = MinimalJson.stringify(payload);
        Map<String, Object> parsed = MinimalJson.parseObject(json);

        assertEquals("Sylhet International Cricket Stadium", parsed.get("venue"));
        assertEquals("৳2,000", parsed.get("priceLabel"));
        assertEquals("Line1\nLine2 \"quoted\" \\ slash", parsed.get("note"));
        assertEquals(Boolean.TRUE, parsed.get("available"));
        assertEquals(42L, ((Number) parsed.get("count")).longValue());
        assertEquals(-12.5, ((Number) parsed.get("coordX")).doubleValue(), 1e-6);

        @SuppressWarnings("unchecked")
        List<Object> tags = (List<Object>) parsed.get("tags");
        assertEquals(List.of("Grand Stand", "North End"), tags);
    }

    @Test
    void rejectsMalformedJson() {
        assertThrows(IllegalArgumentException.class, () -> MinimalJson.parseObject("{\"unterminated\": "));
        assertThrows(IllegalArgumentException.class, () -> MinimalJson.parseArray("[1, 2"));
    }
}
