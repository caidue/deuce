package io.github.caidue.deuce.payment.adapter.out.persistence;

import io.github.caidue.deuce.payment.application.command.port.ChargeRepository;
import io.github.caidue.deuce.payment.domain.Charge;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
class JpaChargeRepository implements ChargeRepository {

    private final EntityManager entityManager;

    JpaChargeRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Optional<Charge> findByIdempotencyKey(String idempotencyKey) {
        return entityManager.createQuery("select c from ChargeEntity c where c.idempotencyKey = :key", ChargeEntity.class)
                .setParameter("key", idempotencyKey)
                .getResultStream().findFirst().map(JpaChargeRepository::toDomain);
    }

    @Override
    public List<Charge> findByBooking(UUID bookingId) {
        return entityManager.createQuery("select c from ChargeEntity c where c.bookingId = :booking", ChargeEntity.class)
                .setParameter("booking", bookingId)
                .getResultStream().map(JpaChargeRepository::toDomain).toList();
    }

    @Override
    public void save(Charge charge) {
        ChargeEntity entity = entityManager.find(ChargeEntity.class, charge.id());
        if (entity == null) {
            entity = new ChargeEntity();
            entity.id = charge.id();
            entity.bookingId = charge.bookingId();
            entity.playerId = charge.playerId();
            entity.amountCents = charge.amountCents();
            entity.idempotencyKey = charge.idempotencyKey();
            entity.providerReference = charge.providerReference();
            entity.status = charge.status().name();
            entity.refundedCents = charge.refundedCents();
            entityManager.persist(entity);
        } else {
            entity.status = charge.status().name();
            entity.refundedCents = charge.refundedCents();
        }
        entityManager.flush();
    }

    private static Charge toDomain(ChargeEntity entity) {
        return Charge.restore(entity.id, entity.bookingId, entity.playerId, entity.amountCents, entity.idempotencyKey,
                entity.providerReference, Charge.Status.valueOf(entity.status), entity.refundedCents);
    }
}
