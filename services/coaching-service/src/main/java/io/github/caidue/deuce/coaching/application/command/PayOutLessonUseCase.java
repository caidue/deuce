package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.PaymentDesk;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog.Report;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;

/**
 * Saga step 5, retriable: pay one part of the price out, once per lesson and payee. While the provider cannot reach
 * the payee this throws, and Temporal tries again with the same key until it is paid.
 */
@ApplicationScoped
public class PayOutLessonUseCase {

    private final PaymentDesk payments;
    private final SagaStepLog sagaSteps;
    private final Clock clock;

    PayOutLessonUseCase(PaymentDesk payments, SagaStepLog sagaSteps, Clock clock) {
        this.payments = payments;
        this.sagaSteps = sagaSteps;
        this.clock = clock;
    }

    public void handle(PayOutLessonCommand command) {
        var payout = command.payout();
        payments.payOut("lesson:" + command.lessonId() + ":" + payout.payee(), command.lessonId(), payout.payee(),
                payout.amountCents());
        sagaSteps.record(Report.done(command.lessonId(), SagaStepLog.Step.PAY_OUT, clock.instant())
                .player(payout.payee(), payout.amountCents()));
    }
}
