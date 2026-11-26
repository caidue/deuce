package io.github.caidue.deuce.payment.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Money paid out to a payee for a reference (a lesson, ADR 0018). Only paid payouts exist. */
public record Payout(UUID id, UUID reference, String payee, long amountCents, String idempotencyKey,
                     String providerReference, Instant paidAt) {

    public Payout {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(payee, "payee");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(providerReference, "providerReference");
        Objects.requireNonNull(paidAt, "paidAt");
        if (amountCents <= 0) {
            throw new IllegalArgumentException("a payout must be positive");
        }
    }
}
