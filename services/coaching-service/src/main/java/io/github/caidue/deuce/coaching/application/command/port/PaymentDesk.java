package io.github.caidue.deuce.coaching.application.command.port;

import io.github.caidue.deuce.coaching.application.saga.StepResult;
import java.util.UUID;

/** payment-service: the player's charge and the payouts, each idempotent per key. */
public interface PaymentDesk {

    /** A business answer: captured, or declined (PAYMENT_DECLINED). */
    StepResult charge(String idempotencyKey, UUID bookingId, String playerId, long amountCents);

    /** Never declined; throws while the payee cannot be reached, and the same key may be tried again. */
    void payOut(String idempotencyKey, UUID lessonId, String payee, long amountCents);

    /** Refunds the player up to {@code amountCents} of the court booking's charge; refunding twice refunds nothing more. */
    void refund(UUID bookingId, long amountCents);

    /** Takes a payout back from its payee (ADR 0021); throws while the payee cannot be reached. */
    void reversePayout(String idempotencyKey, UUID lessonId, String payee);
}
