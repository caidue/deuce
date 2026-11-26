package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.PlayerId;
import java.time.Instant;
import java.util.Optional;

/** {@code bookingId}: chosen by the client to make the hold idempotent (ADR 0020), or empty for a new id. */
public record HoldCourtCommand(CourtId court, Instant startsAt, PlayerId player, Optional<BookingId> bookingId) {}
