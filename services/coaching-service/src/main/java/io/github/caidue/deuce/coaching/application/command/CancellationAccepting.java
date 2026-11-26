package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.Coaches;
import io.github.caidue.deuce.coaching.application.command.port.LessonEventPublisher;
import io.github.caidue.deuce.coaching.application.command.port.Lessons;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.coaching.domain.Lesson;
import io.github.caidue.deuce.coaching.domain.LessonEvent;
import io.github.caidue.deuce.coaching.domain.LessonRefused;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.UUID;

/**
 * The pivot of the cancellation saga (ADR 0021), in its own transaction under the lesson's lock: the lesson is cancelled
 * and LessonCancelled goes out, or the cancellation is refused. Nothing after it may say no.
 */
@ApplicationScoped
public class CancellationAccepting {

    private final Lessons lessons;
    private final Coaches coaches;
    private final LessonEventPublisher events;
    private final SagaStepLog sagaSteps;

    CancellationAccepting(Lessons lessons, Coaches coaches, LessonEventPublisher events, SagaStepLog sagaSteps) {
        this.lessons = lessons;
        this.coaches = coaches;
        this.events = events;
        this.sagaSteps = sagaSteps;
    }

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public Lesson accept(UUID lessonId, Instant now) {
        Lesson lesson = lessons.lock(lessonId).orElseThrow(() -> new LessonRefused(
                LessonRefused.Reason.LESSON_NOT_FOUND, "No lesson " + lessonId));
        if (lesson.cancel(now)) {
            lessons.save(lesson);
            events.publish(new LessonEvent.Cancelled(lesson, coaches.find(lesson.coachId()).orElseThrow(), now));
            Report cancelled = Report.done(lessonId, SagaStepLog.Step.CANCEL_LESSON, now)
                    .player(lesson.playerId(), lesson.refundCents());
            sagaSteps.record(lesson.cancellationFeeCents() > 0 ? cancelled.because("LATE_CANCELLATION") : cancelled);
        }
        return lesson;
    }
}
