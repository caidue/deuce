package io.github.caidue.deuce.payment.application.command.port;

/**
 * The payment provider (simulated). It is an external system: what it captures stays captured even if our
 * transaction rolls back, so every call carries an idempotency key and a repeated call returns the first answer.
 */
public interface PaymentProvider {

    ProviderResult charge(String idempotencyKey, String playerId, long amountCents);

    /** Refunds a capture. Refunding twice is fine. */
    void refund(String reference);

    /** Refunds part of a capture (ADR 0022). Refunding twice is fine. */
    void refund(String reference, long amountCents);

    /**
     * Pays money out to a payee and returns the provider's reference. A payout is never declined; if the payee
     * cannot be reached it throws {@link io.github.caidue.deuce.payment.domain.PayeeUnreachable}, and the same key may be tried again.
     */
    String payOut(String idempotencyKey, String payee, long amountCents);

    /** Takes a payout back from the payee (ADR 0021). Like a payout: never declined, may throw PayeeUnreachable. */
    String reversePayout(String idempotencyKey, String payee, long amountCents);
}
