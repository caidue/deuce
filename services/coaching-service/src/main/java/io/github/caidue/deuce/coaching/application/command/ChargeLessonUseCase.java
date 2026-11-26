package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.PaymentDesk;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;

/** Saga step 3, the pivot: charge the player the lesson's price, once per lesson. */
@ApplicationScoped
public class ChargeLessonUseCase {

    private final PaymentDesk payments;
    private final SagaStepLog sagaSteps;
    private final Clock clock;

    ChargeLessonUseCase(PaymentDesk payments, SagaStepLog sagaSteps, Clock clock) {
        this.payments = payments;
        this.sagaSteps = sagaSteps;
        this.clock = clock;
    }

    public StepResult handle(ChargeLessonCommand command) {
        var request = command.request();
        StepResult charged = payments.charge("lesson:" + request.lessonId(), command.bookingId(), request.playerId(),
                request.priceCents());
        Report report = Report.done(request.lessonId(), SagaStepLog.Step.CHARGE_LESSON, clock.instant())
                .player(request.playerId(), request.priceCents());
        sagaSteps.record(charged.succeeded() ? report : report.rejected(charged.reason()));
        return charged;
    }
}
