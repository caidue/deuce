package io.github.caidue.deuce.coaching.application.saga;

import java.util.UUID;

/** How the saga ended: SETTLED, or FAILED with the reason. */
public record LessonOutcome(UUID lessonId, String status, String failureReason) {}
