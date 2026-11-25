package io.github.caidue.deuce.notification.application.query.view;

import java.time.Instant;
import java.util.UUID;

public record NotificationView(UUID id, UUID bookingId, String kind, String text, Instant createdAt) {}
