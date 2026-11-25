package io.github.caidue.deuce.payment.adapter.out.psp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** The simulated provider's own ledger. In a real system this lives at the provider, not in our database. */
@Entity
@Table(name = "psp_transaction")
class PspTransactionEntity {

    @Id
    UUID reference;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    String idempotencyKey;

    @Column(name = "player_id", nullable = false)
    String playerId;

    @Column(name = "amount_cents", nullable = false)
    long amountCents;

    @Column(nullable = false)
    String status;

    @Column(name = "created_at", nullable = false)
    Instant createdAt;
}
