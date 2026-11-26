package io.github.caidue.deuce.payment.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payout")
class PayoutEntity {

    @Id
    UUID id;

    @Column(nullable = false)
    UUID reference;

    @Column(nullable = false)
    String payee;

    @Column(name = "amount_cents", nullable = false)
    long amountCents;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    String idempotencyKey;

    @Column(name = "provider_reference", nullable = false)
    String providerReference;

    @Column(name = "paid_at", nullable = false)
    Instant paidAt;

    @Column(nullable = false)
    String status;

    @Column(name = "reversed_at")
    Instant reversedAt;

    @Column(name = "reversal_reference")
    String reversalReference;
}
