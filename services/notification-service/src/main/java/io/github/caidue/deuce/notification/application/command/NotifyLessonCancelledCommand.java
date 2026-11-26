package io.github.caidue.deuce.notification.application.command;

import java.time.Instant;
import java.util.UUID;

public record NotifyLessonCancelledCommand(UUID lessonId, String playerId, String coachName, Instant startsAt,
                                           long refundCents, long feeCents) {}
