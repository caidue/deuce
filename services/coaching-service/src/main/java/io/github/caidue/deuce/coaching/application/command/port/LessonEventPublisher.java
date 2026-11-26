package io.github.caidue.deuce.coaching.application.command.port;

import io.github.caidue.deuce.coaching.domain.LessonEvent;

public interface LessonEventPublisher {

    /** Through the outbox (ADR 0009), in the transaction that changed the lesson. */
    void publish(LessonEvent event);
}
