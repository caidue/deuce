package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.PaymentDesk;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog;
import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.coaching.domain.Lesson;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;

/**
 * Cancellation step: the player gets the price back at once, less the court fee if late (ADR 0021, ADR 0022);
 * refunding twice refunds nothing more.
 */
@ApplicationScoped
public class RefundLessonUseCase {

    private final PaymentDesk payments;
    private final LessonStore store;
    private final SagaStepLog sagaSteps;
    private final Clock clock;

    RefundLessonUseCase(PaymentDesk payments, LessonStore store, SagaStepLog sagaSteps, Clock clock) {
        this.payments = payments;
        this.store = store;
        this.sagaSteps = sagaSteps;
        this.clock = clock;
    }

    public void handle(RefundLessonCommand command) {
        payments.refund(command.bookingId(), command.refundCents());
        Lesson lesson = store.current(command.lessonId());
        sagaSteps.record(Report.done(command.lessonId(), SagaStepLog.Step.REFUND_LESSON, clock.instant())
                .because("CANCELLED_BY_PLAYER").player(lesson.playerId(), command.refundCents()));
    }
}
