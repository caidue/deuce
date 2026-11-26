package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.PaymentDesk;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Saga step 5, retriable: pay one part of the price out, once per lesson and payee. While the provider cannot reach
 * the payee this throws, and Temporal tries again with the same key until it is paid.
 */
@ApplicationScoped
public class PayOutLessonUseCase {

    private final PaymentDesk payments;

    PayOutLessonUseCase(PaymentDesk payments) {
        this.payments = payments;
    }

    public void handle(PayOutLessonCommand command) {
        payments.payOut("lesson:" + command.lessonId() + ":" + command.payout().payee(), command.lessonId(),
                command.payout().payee(), command.payout().amountCents());
    }
}
