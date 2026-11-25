package io.github.caidue.deuce.booking.adapter.in.rest;

import java.time.Instant;
import java.util.UUID;

public record HoldCourtResponse(UUID bookingId, Instant holdExpiresAt) {}
