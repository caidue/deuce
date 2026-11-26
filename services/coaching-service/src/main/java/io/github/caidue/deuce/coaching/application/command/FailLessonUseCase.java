package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.Coaches;
import io.github.caidue.deuce.coaching.application.command.port.LessonEventPublisher;
import io.github.caidue.deuce.coaching.application.command.port.Lessons;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.coaching.domain.Lesson;
import io.github.caidue.deuce.coaching.domain.LessonEvent;
import io.github.caidue.deuce.coaching.domain.LessonRefused;
import io.github.caidue.deuce.coaching.domain.LessonStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/**
 * Compensation of the reservation: the lesson failed, the coach's hour is free again, and LessonFailed goes out in the
 * same transaction (ADR 0020). A retried step finds the lesson failed already and announces nothing twice.
 */
@ApplicationScoped
public class FailLessonUseCase {

    private final Lessons lessons;
    private final Coaches coaches;
    private final LessonEventPublisher events;
    private final SagaStepLog sagaSteps;
    private final Clock clock;

    FailLessonUseCase(Lessons lessons, Coaches coaches, LessonEventPublisher events, SagaStepLog sagaSteps, Clock clock) {
        this.lessons = lessons;
        this.coaches = coaches;
        this.events = events;
        this.sagaSteps = sagaSteps;
        this.clock = clock;
    }

    @Transactional
    public void handle(FailLessonCommand command) {
        Lesson lesson = lessons.find(command.lessonId()).orElseThrow(() -> new LessonRefused(
                LessonRefused.Reason.LESSON_NOT_FOUND, "No lesson " + command.lessonId()));
        if (lesson.status() != LessonStatus.PENDING) {
            return;
        }
        lesson.failed(command.reason());
        lessons.save(lesson);
        events.publish(new LessonEvent.Failed(lesson, coaches.find(lesson.coachId()).orElseThrow(), clock.instant()));
        sagaSteps.record(Report.done(command.lessonId(), SagaStepLog.Step.RELEASE_COACH, clock.instant())
                .because(lesson.failureReason()).player(lesson.playerId(), null));
    }
}
