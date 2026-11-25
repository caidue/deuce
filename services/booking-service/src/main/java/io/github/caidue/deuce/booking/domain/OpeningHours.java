package io.github.caidue.deuce.booking.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Objects;

/** Daily opening hours of a court in the club's local time. A slot must start and end within them. */
public record OpeningHours(LocalTime opensAt, LocalTime closesAt, ZoneId zone) {

    public OpeningHours {
        Objects.requireNonNull(opensAt, "opensAt");
        Objects.requireNonNull(closesAt, "closesAt");
        Objects.requireNonNull(zone, "zone");
        if (!opensAt.isBefore(closesAt)) {
            throw new IllegalArgumentException("a court must open before it closes");
        }
    }

    public boolean contains(Slot slot) {
        LocalDateTime start = LocalDateTime.ofInstant(slot.startsAt(), zone);
        LocalDateTime end = LocalDateTime.ofInstant(slot.endsAt(), zone);
        LocalDate day = start.toLocalDate();
        return !start.isBefore(day.atTime(opensAt)) && !end.isAfter(day.atTime(closesAt));
    }
}
