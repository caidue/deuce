package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.coaching.domain.Lesson;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;

/** Last cancellation step: all money went back, the lesson is REFUNDED (ADR 0021). */
@ApplicationScoped
public class CloseLessonUseCase {

    private final LessonStore store;
    private final SagaStepLog sagaSteps;
    private final Clock clock;

    CloseLessonUseCase(LessonStore store, SagaStepLog sagaSteps, Clock clock) {
        this.store = store;
        this.sagaSteps = sagaSteps;
        this.clock = clock;
    }

    public void handle(CloseLessonCommand command) {
        Lesson lesson = store.update(command.lessonId(), Lesson::refunded);
        sagaSteps.record(Report.done(command.lessonId(), SagaStepLog.Step.CLOSE_LESSON, clock.instant())
                .player(lesson.playerId(), null));
    }
}
