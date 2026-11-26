package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.CourtDesk;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;

/** Saga step 2: confirm the court, before any money moves; it can still fail if the hold ran out. */
@ApplicationScoped
public class ConfirmLessonCourtUseCase {

    private final CourtDesk courts;
    private final SagaStepLog sagaSteps;
    private final Clock clock;

    ConfirmLessonCourtUseCase(CourtDesk courts, SagaStepLog sagaSteps, Clock clock) {
        this.courts = courts;
        this.sagaSteps = sagaSteps;
        this.clock = clock;
    }

    public StepResult handle(ConfirmLessonCourtCommand command) {
        StepResult confirmed = courts.confirm(command.bookingId());
        Report report = Report.done(command.lessonId(), SagaStepLog.Step.CONFIRM_BOOKING, clock.instant());
        sagaSteps.record(confirmed.succeeded() ? report : report.rejected(confirmed.reason()));
        return confirmed;
    }
}
