package io.github.caidue.deuce.coaching.application.command.port;

import io.github.caidue.deuce.coaching.application.saga.CancellationRequest;
import io.github.caidue.deuce.coaching.application.saga.LessonRequest;

/** Starts the lesson saga durably (Temporal); starting it twice for one lesson runs it once. */
public interface LessonRunner {

    void start(LessonRequest request);

    /** Starts the cancellation saga of a lesson (ADR 0021); starting it twice runs it once. */
    void startCancellation(CancellationRequest request);
}
