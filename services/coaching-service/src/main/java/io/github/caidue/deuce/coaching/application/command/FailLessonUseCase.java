package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog.Report;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;

/** Compensation of the reservation: the lesson failed, the coach's hour is free again. */
@ApplicationScoped
public class FailLessonUseCase {

    private final LessonStore store;
    private final SagaStepLog sagaSteps;
    private final Clock clock;

    FailLessonUseCase(LessonStore store, SagaStepLog sagaSteps, Clock clock) {
        this.store = store;
        this.sagaSteps = sagaSteps;
        this.clock = clock;
    }

    public void handle(FailLessonCommand command) {
        var lesson = store.update(command.lessonId(), failed -> failed.failed(command.reason()));
        sagaSteps.record(Report.done(command.lessonId(), SagaStepLog.Step.RELEASE_COACH, clock.instant())
                .because(lesson.failureReason()).player(lesson.playerId(), null));
    }
}
