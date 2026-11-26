package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.Coaches;
import io.github.caidue.deuce.coaching.application.command.port.LessonEventPublisher;
import io.github.caidue.deuce.coaching.application.command.port.Lessons;
import io.github.caidue.deuce.coaching.domain.Lesson;
import io.github.caidue.deuce.coaching.domain.LessonEvent;
import io.github.caidue.deuce.coaching.domain.LessonRefused;
import io.github.caidue.deuce.coaching.domain.LessonStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/**
 * Saga step 4: past the pivot, the lesson is booked, and LessonBooked goes out in the same transaction (ADR 0020).
 * A retried step finds the lesson booked already and announces nothing twice.
 */
@ApplicationScoped
public class MarkLessonBookedUseCase {

    private final Lessons lessons;
    private final Coaches coaches;
    private final LessonEventPublisher events;
    private final Clock clock;

    MarkLessonBookedUseCase(Lessons lessons, Coaches coaches, LessonEventPublisher events, Clock clock) {
        this.lessons = lessons;
        this.coaches = coaches;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public void handle(MarkLessonBookedCommand command) {
        Lesson lesson = lessons.find(command.lessonId()).orElseThrow(() -> new LessonRefused(
                LessonRefused.Reason.LESSON_NOT_FOUND, "No lesson " + command.lessonId()));
        if (lesson.status() != LessonStatus.PENDING) {
            return;
        }
        lesson.booked();
        lessons.save(lesson);
        events.publish(new LessonEvent.Booked(lesson, coaches.find(lesson.coachId()).orElseThrow(), clock.instant()));
    }
}
