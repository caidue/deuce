package io.github.caidue.deuce.coaching.application.command;

import java.util.UUID;

public record ConfirmLessonCourtCommand(UUID lessonId, UUID bookingId) {}
