package io.github.caidue.deuce.coaching.application.command;

import java.util.UUID;

public record FailLessonCommand(UUID lessonId, String reason) {}
