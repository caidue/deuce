package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.Lessons;
import io.github.caidue.deuce.coaching.domain.Lesson;
import io.github.caidue.deuce.coaching.domain.LessonRefused;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Reads and changes a lesson, each in a transaction of its own: the saga's steps call other services in between,
 * and no transaction is held across a remote call.
 */
@ApplicationScoped
public class LessonStore {

    private final Lessons lessons;

    LessonStore(Lessons lessons) {
        this.lessons = lessons;
    }

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public Lesson current(UUID lessonId) {
        return lessons.find(lessonId).orElseThrow(() -> new LessonRefused(LessonRefused.Reason.LESSON_NOT_FOUND,
                "No lesson " + lessonId));
    }

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public Lesson update(UUID lessonId, Consumer<Lesson> change) {
        Lesson lesson = current(lessonId);
        change.accept(lesson);
        lessons.save(lesson);
        return lesson;
    }
}
