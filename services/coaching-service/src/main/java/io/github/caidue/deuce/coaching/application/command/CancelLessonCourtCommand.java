package io.github.caidue.deuce.coaching.application.command;

import java.util.UUID;

public record CancelLessonCourtCommand(UUID lessonId, UUID bookingId, String reason) {}
