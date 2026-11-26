package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.PaymentDesk;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog.Report;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;

/**
 * Cancellation step: take one payout back from its payee (ADR 0021), once per lesson and payee. While the payee cannot
 * be reached this throws, and Temporal tries again with the same key.
 */
@ApplicationScoped
public class ReverseLessonPayoutUseCase {

    private final PaymentDesk payments;
    private final SagaStepLog sagaSteps;
    private final Clock clock;

    ReverseLessonPayoutUseCase(PaymentDesk payments, SagaStepLog sagaSteps, Clock clock) {
        this.payments = payments;
        this.sagaSteps = sagaSteps;
        this.clock = clock;
    }

    public void handle(ReverseLessonPayoutCommand command) {
        var payout = command.payout();
        payments.reversePayout("lesson:" + command.lessonId() + ":" + payout.payee() + ":reversal", command.lessonId(),
                payout.payee());
        sagaSteps.record(Report.done(command.lessonId(), SagaStepLog.Step.REVERSE_PAYOUT, clock.instant())
                .because("CANCELLED_BY_PLAYER").player(payout.payee(), payout.amountCents()));
    }
}
