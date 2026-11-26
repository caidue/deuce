package io.github.caidue.deuce.booking.adapter.in.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

/** {@code bookingId} is optional: a client that chooses it can repeat the request and gets the same hold back. */
public record HoldCourtRequest(@NotBlank String courtId, @NotNull Instant startsAt, @NotBlank String playerId,
                               UUID bookingId) {}
