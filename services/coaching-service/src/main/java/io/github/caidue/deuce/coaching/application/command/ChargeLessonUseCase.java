package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.PaymentDesk;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import jakarta.enterprise.context.ApplicationScoped;

/** Saga step 3, the pivot: charge the player the lesson's price, once per lesson. */
@ApplicationScoped
public class ChargeLessonUseCase {

    private final PaymentDesk payments;

    ChargeLessonUseCase(PaymentDesk payments) {
        this.payments = payments;
    }

    public StepResult handle(ChargeLessonCommand command) {
        var request = command.request();
        return payments.charge("lesson:" + request.lessonId(), command.bookingId(), request.playerId(),
                request.priceCents());
    }
}
