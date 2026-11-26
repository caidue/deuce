package io.github.caidue.deuce.notification.application.command;

import java.time.Instant;
import java.util.UUID;

public record NotifyLessonBookedCommand(UUID lessonId, String playerId, String coachName, String courtId, Instant startsAt, long priceCents) {}
