package io.github.caidue.deuce.payment.adapter.out.persistence;

import io.github.caidue.deuce.payment.application.command.port.PayoutRepository;
import io.github.caidue.deuce.payment.domain.Payout;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;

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
                .map(JpaPayoutRepository::toDomain);
    }

    @Override
    public Optional<Payout> lock(UUID reference, String payee) {
        return entityManager.createQuery(
                        "select p from PayoutEntity p where p.reference = :reference and p.payee = :payee order by p.paidAt",
                        PayoutEntity.class)
                .setParameter("reference", reference)
                .setParameter("payee", payee)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultStream()
                .findFirst()
                .map(JpaPayoutRepository::toDomain);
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
        copy(payout, entity);
        entityManager.persist(entity);
    }

    @Override
    public void save(Payout payout) {
        copy(payout, entityManager.find(PayoutEntity.class, payout.id()));
    }

    private static void copy(Payout payout, PayoutEntity entity) {
        entity.status = payout.status().name();
        entity.reversedAt = payout.reversedAt();
        entity.reversalReference = payout.reversalReference();
    }

    private static Payout toDomain(PayoutEntity p) {
        return Payout.restore(p.id, p.reference, p.payee, p.amountCents, p.idempotencyKey, p.providerReference, p.paidAt,
                Payout.Status.valueOf(p.status), p.reversedAt, p.reversalReference);
    }
}
