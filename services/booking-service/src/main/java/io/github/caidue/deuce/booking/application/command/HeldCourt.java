package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.domain.BookingId;
import java.time.Instant;

/** Result of {@link HoldCourtUseCase}: the booking and when its hold expires; {@code repeated} if the client asked before. */
public record HeldCourt(BookingId bookingId, Instant holdExpiresAt, boolean repeated) {

    public HeldCourt(BookingId bookingId, Instant holdExpiresAt) {
        this(bookingId, holdExpiresAt, false);
    }
}
