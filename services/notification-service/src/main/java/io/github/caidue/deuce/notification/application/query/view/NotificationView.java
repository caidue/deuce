package io.github.caidue.deuce.notification.application.query.view;

import java.time.Instant;
import java.util.UUID;

/** A notice about a booking, a tournament or a lesson; the other ids are null. */
public record NotificationView(UUID id, UUID bookingId, UUID tournamentId, UUID lessonId, String kind, String text,
                               Instant createdAt) {}
