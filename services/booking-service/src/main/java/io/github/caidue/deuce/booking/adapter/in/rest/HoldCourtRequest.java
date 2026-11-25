package io.github.caidue.deuce.booking.adapter.in.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record HoldCourtRequest(@NotBlank String courtId, @NotNull Instant startsAt, @NotBlank String playerId) {}
