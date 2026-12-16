package com.ridehailing.model.ride;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

public final class TimelineEntry {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final LocalDateTime at;
    private final RideStatus status;
    private final String note;

    public TimelineEntry(LocalDateTime at, RideStatus status, String note) {
        this.at = Objects.requireNonNull(at);
        this.status = Objects.requireNonNull(status);
        this.note = Objects.requireNonNull(note);
    }

    public LocalDateTime getAt() { return at; }
    public RideStatus getStatus() { return status; }
    public String getNote() { return note; }

    @Override
    public String toString() {
        return "[" + at.format(FMT) + "] " + status.name() + " - " + note;
    }
}
