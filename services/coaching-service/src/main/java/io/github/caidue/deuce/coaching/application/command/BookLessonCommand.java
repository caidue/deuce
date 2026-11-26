package io.github.caidue.deuce.coaching.application.command;

import java.time.Instant;

public record BookLessonCommand(String coachId, String playerId, String courtId, Instant startsAt) {}
