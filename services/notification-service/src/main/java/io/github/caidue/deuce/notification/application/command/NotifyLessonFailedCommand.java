package io.github.caidue.deuce.notification.application.command;

import java.time.Instant;
import java.util.UUID;

public record NotifyLessonFailedCommand(UUID lessonId, String playerId, String coachName, Instant startsAt, String reason) {}
