package io.github.caidue.deuce.booking.application.command.port;

import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.Slot;
import java.time.Instant;
import java.util.Optional;

/** Short-lived, exclusive holds on slots (Redis with a TTL). */
public interface CourtHolds {

    /** Holds the slot for the booking. Returns when the hold expires, or empty if someone else holds it. */
    Optional<Instant> tryHold(Slot slot, BookingId booking);

    boolean isHeldBy(Slot slot, BookingId booking);

    /** Releases the hold if, and only if, the booking still owns it. */
    void release(Slot slot, BookingId booking);
}
