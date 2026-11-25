package io.github.caidue.deuce.booking.application.query.view;

import java.time.Instant;
import java.util.UUID;

/** status is HELD, CONFIRMED, CANCELLED or EXPIRED (a hold that ran out without confirmation). */
public record BookingView(UUID id, String courtId, String playerId, Instant startsAt, Instant endsAt,
                          String status, Instant holdExpiresAt) {}
