package io.github.caidue.deuce.coaching.application.command.port;

import io.github.caidue.deuce.coaching.application.saga.StepResult;
import java.util.UUID;

/** payment-service: the player's charge and the payouts, each idempotent per key. */
public interface PaymentDesk {

    /** A business answer: captured, or declined (PAYMENT_DECLINED). */
    StepResult charge(String idempotencyKey, UUID bookingId, String playerId, long amountCents);

    /** Never declined; throws while the payee cannot be reached, and the same key may be tried again. */
    void payOut(String idempotencyKey, UUID lessonId, String payee, long amountCents);
}
