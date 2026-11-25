package io.github.caidue.deuce.payment.adapter.out.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "payment_intent")
class PaymentIntentEntity {

    @Id
    @Column(name = "booking_id")
    UUID bookingId;

    @Column(name = "saga_type")
    String sagaType;

    @Column(name = "quota_reserved", nullable = false)
    boolean quotaReserved;

    @Column(nullable = false)
    String status;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "payment_intent_share", joinColumns = @JoinColumn(name = "booking_id"))
    @OrderColumn(name = "position")
    List<ShareEmbeddable> shares = new ArrayList<>();

    @Embeddable
    static class ShareEmbeddable {

        @Column(name = "player_id", nullable = false)
        String playerId;

        @Column(name = "amount_cents", nullable = false)
        long amountCents;
    }
}
