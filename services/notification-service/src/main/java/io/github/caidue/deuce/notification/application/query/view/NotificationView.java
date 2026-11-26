package io.github.caidue.deuce.notification.application.query.view;

import java.time.Instant;
import java.util.UUID;

/** A notice about a booking or a tournament; the other id is null. */
public record NotificationView(UUID id, UUID bookingId, UUID tournamentId, String kind, String text, Instant createdAt) {}
