package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.domain.Lesson;
import jakarta.enterprise.context.ApplicationScoped;

/** Saga step 4: past the pivot, the lesson is booked. */
@ApplicationScoped
public class MarkLessonBookedUseCase {

    private final LessonStore store;

    MarkLessonBookedUseCase(LessonStore store) {
        this.store = store;
    }

    public void handle(MarkLessonBookedCommand command) {
        store.update(command.lessonId(), Lesson::booked);
    }
}
