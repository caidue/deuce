package io.github.caidue.deuce.coaching.application.command;

import jakarta.enterprise.context.ApplicationScoped;

/** Compensation of the reservation: the lesson failed, the coach's hour is free again. */
@ApplicationScoped
public class FailLessonUseCase {

    private final LessonStore store;

    FailLessonUseCase(LessonStore store) {
        this.store = store;
    }

    public void handle(FailLessonCommand command) {
        store.update(command.lessonId(), lesson -> lesson.failed(command.reason()));
    }
}
