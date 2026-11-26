package io.github.caidue.deuce.coaching.application.command;

import java.util.UUID;

public record RefundLessonCommand(UUID lessonId, UUID bookingId, long refundCents) {}
