package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.coaching.domain.Lesson;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;

/** Saga step 6: coach and club are paid. */
@ApplicationScoped
public class SettleLessonUseCase {

    private final LessonStore store;
    private final SagaStepLog sagaSteps;
    private final Clock clock;

    SettleLessonUseCase(LessonStore store, SagaStepLog sagaSteps, Clock clock) {
        this.store = store;
        this.sagaSteps = sagaSteps;
        this.clock = clock;
    }

    public void handle(SettleLessonCommand command) {
        Lesson lesson = store.update(command.lessonId(), Lesson::settled);
        sagaSteps.record(Report.done(command.lessonId(), SagaStepLog.Step.SETTLE_LESSON, clock.instant())
                .player(lesson.playerId(), lesson.priceCents()));
    }
}
