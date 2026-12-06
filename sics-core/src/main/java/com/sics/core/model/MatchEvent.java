package com.sics.core.model;

import java.util.Objects;

/** Scheduled cricket match hosted at Sylhet International Cricket Stadium. */
public final class MatchEvent {
    private final long id;
    private final String title;
    private final MatchFormat format;
    private final String matchDateIso;
    private final String venue;

    public MatchEvent(long id, String title, MatchFormat format, String matchDateIso, String venue) {
        this.id = id;
        this.title = Objects.requireNonNull(title, "title");
        this.format = Objects.requireNonNull(format, "format");
        this.matchDateIso = Objects.requireNonNull(matchDateIso, "matchDateIso");
        this.venue = Objects.requireNonNull(venue, "venue");
    }

    public long getId() { return id; }
    public String getTitle() { return title; }
    public MatchFormat getFormat() { return format; }
    public String getMatchDateIso() { return matchDateIso; }
    public String getVenue() { return venue; }
}
