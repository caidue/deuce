package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.CourtDesk;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog.Report;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;

/** Compensation of steps 1 and 2: give the court back. */
@ApplicationScoped
public class CancelLessonCourtUseCase {

    private final CourtDesk courts;
    private final SagaStepLog sagaSteps;
    private final Clock clock;

    CancelLessonCourtUseCase(CourtDesk courts, SagaStepLog sagaSteps, Clock clock) {
        this.courts = courts;
        this.sagaSteps = sagaSteps;
        this.clock = clock;
    }

    public void handle(CancelLessonCourtCommand command) {
        courts.cancel(command.bookingId());
        sagaSteps.record(Report.done(command.lessonId(), SagaStepLog.Step.CANCEL_BOOKING, clock.instant())
                .because(command.reason()));
    }
}
