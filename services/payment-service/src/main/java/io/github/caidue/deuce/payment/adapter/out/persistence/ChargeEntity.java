package io.github.caidue.deuce.payment.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "charge")
class ChargeEntity {

    @Id
    UUID id;

    @Column(name = "booking_id", nullable = false)
    UUID bookingId;

    @Column(name = "player_id", nullable = false)
    String playerId;

    @Column(name = "amount_cents", nullable = false)
    long amountCents;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    String idempotencyKey;

    @Column(name = "provider_reference")
    String providerReference;

    @Column(nullable = false)
    String status;

    @Column(name = "refunded_cents", nullable = false)
    long refundedCents;
}
