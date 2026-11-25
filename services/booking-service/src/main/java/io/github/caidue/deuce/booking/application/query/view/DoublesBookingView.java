package io.github.caidue.deuce.booking.application.query.view;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** status is PENDING (saga running), CONFIRMED or FAILED (see failureReason). */
public record DoublesBookingView(UUID id, String sagaType, String courtId, Instant startsAt, Instant endsAt,
                                 List<String> playerIds, long priceCents, String status, String failureReason,
                                 Instant holdExpiresAt) {}
