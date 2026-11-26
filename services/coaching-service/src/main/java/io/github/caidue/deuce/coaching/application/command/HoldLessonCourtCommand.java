package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.saga.LessonRequest;

public record HoldLessonCourtCommand(LessonRequest request) {}
