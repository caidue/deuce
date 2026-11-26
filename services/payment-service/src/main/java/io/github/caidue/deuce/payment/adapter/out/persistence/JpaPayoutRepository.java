package io.github.caidue.deuce.payment.adapter.out.persistence;

import io.github.caidue.deuce.payment.application.command.port.PayoutRepository;
import io.github.caidue.deuce.payment.domain.Payout;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import java.util.Optional;

@ApplicationScoped
class JpaPayoutRepository implements PayoutRepository {

    private final EntityManager entityManager;

    JpaPayoutRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Optional<Payout> byIdempotencyKey(String idempotencyKey) {
        return entityManager.createQuery("select p from PayoutEntity p where p.idempotencyKey = :key", PayoutEntity.class)
                .setParameter("key", idempotencyKey)
                .getResultStream()
                .findFirst()
                .map(p -> new Payout(p.id, p.reference, p.payee, p.amountCents, p.idempotencyKey, p.providerReference,
                        p.paidAt));
    }

    @Override
    public void add(Payout payout) {
        PayoutEntity entity = new PayoutEntity();
        entity.id = payout.id();
        entity.reference = payout.reference();
        entity.payee = payout.payee();
        entity.amountCents = payout.amountCents();
        entity.idempotencyKey = payout.idempotencyKey();
        entity.providerReference = payout.providerReference();
        entity.paidAt = payout.paidAt();
        entityManager.persist(entity);
    }
}
