package io.github.caidue.deuce.booking.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** One hour on one court. Slots start on the full hour. */
public record Slot(CourtId court, Instant startsAt) {

    public static final Duration LENGTH = Duration.ofHours(1);

    public Slot {
        Objects.requireNonNull(court, "court");
        Objects.requireNonNull(startsAt, "startsAt");
        if (!startsAt.truncatedTo(ChronoUnit.HOURS).equals(startsAt)) {
            throw new BookingRejectedException(
                    BookingRejectedException.Reason.NOT_ON_FULL_HOUR, "Slots start on the full hour: " + startsAt);
        }
    }

    public Instant endsAt() {
        return startsAt.plus(LENGTH);
    }
}
