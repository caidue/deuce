package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.domain.BookingId;
import java.time.Instant;

/** Result of {@link HoldCourtUseCase}: the new booking and when its hold expires. */
public record HeldCourt(BookingId bookingId, Instant holdExpiresAt) {}
