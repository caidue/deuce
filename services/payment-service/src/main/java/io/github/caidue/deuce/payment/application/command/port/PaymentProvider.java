package io.github.caidue.deuce.payment.application.command.port;

/**
 * The payment provider (simulated). It is an external system: what it captures stays captured even if our
 * transaction rolls back, so every call carries an idempotency key and a repeated call returns the first answer.
 */
public interface PaymentProvider {

    ProviderResult charge(String idempotencyKey, String playerId, long amountCents);

    /** Refunds a capture. Refunding twice is fine. */
    void refund(String reference);
}
