package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.domain.Lesson;
import jakarta.enterprise.context.ApplicationScoped;

/** Saga step 6: coach and club are paid. */
@ApplicationScoped
public class SettleLessonUseCase {

    private final LessonStore store;

    SettleLessonUseCase(LessonStore store) {
        this.store = store;
    }

    public void handle(SettleLessonCommand command) {
        store.update(command.lessonId(), Lesson::settled);
    }
}
