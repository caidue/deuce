package io.github.caidue.deuce.payment.adapter.out.persistence;

import io.github.caidue.deuce.payment.application.command.port.PaymentIntentRepository;
import io.github.caidue.deuce.payment.domain.PaymentIntent;
import io.github.caidue.deuce.payment.domain.Share;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.UUID;

@ApplicationScoped
class JpaPaymentIntentRepository implements PaymentIntentRepository {

    private final EntityManager entityManager;

    JpaPaymentIntentRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public PaymentIntent lockOrOpen(UUID bookingId) {
        // Two events of one booking may be handled at the same time (different topics): create the row if
        // missing, then lock it, so the second handler waits and sees what the first one did.
        entityManager.createNativeQuery("""
                        INSERT INTO payment_intent (booking_id, quota_reserved, status) VALUES (?1, false, 'OPEN')
                        ON CONFLICT (booking_id) DO NOTHING
                        """)
                .setParameter(1, bookingId)
                .executeUpdate();
        PaymentIntentEntity entity = entityManager.find(PaymentIntentEntity.class, bookingId, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(entity);
        return PaymentIntent.restore(entity.bookingId, entity.sagaType,
                entity.shares.stream().map(s -> new Share(s.playerId, s.amountCents)).toList(),
                entity.quotaReserved, PaymentIntent.Status.valueOf(entity.status));
    }

    @Override
    public void save(PaymentIntent intent) {
        PaymentIntentEntity entity = entityManager.find(PaymentIntentEntity.class, intent.bookingId());
        entity.sagaType = intent.sagaType();
        entity.quotaReserved = intent.isQuotaReserved();
        entity.status = intent.status().name();
        if (entity.shares.isEmpty()) {
            for (Share share : intent.shares()) {
                PaymentIntentEntity.ShareEmbeddable embeddable = new PaymentIntentEntity.ShareEmbeddable();
                embeddable.playerId = share.playerId();
                embeddable.amountCents = share.amountCents();
                entity.shares.add(embeddable);
            }
        }
    }
}
