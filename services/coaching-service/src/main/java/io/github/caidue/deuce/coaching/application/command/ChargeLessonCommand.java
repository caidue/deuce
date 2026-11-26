package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.saga.LessonRequest;
import java.util.UUID;

public record ChargeLessonCommand(LessonRequest request, UUID bookingId) {}
