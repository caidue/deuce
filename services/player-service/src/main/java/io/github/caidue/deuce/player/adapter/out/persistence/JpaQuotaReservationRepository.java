package io.github.caidue.deuce.player.adapter.out.persistence;

import io.github.caidue.deuce.player.application.command.port.QuotaReservationRepository;
import io.github.caidue.deuce.player.domain.QuotaReservation;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
class JpaQuotaReservationRepository implements QuotaReservationRepository {

    private final EntityManager entityManager;

    JpaQuotaReservationRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Optional<QuotaReservation> find(UUID bookingId) {
        return Optional.ofNullable(entityManager.find(QuotaReservationEntity.class, bookingId))
                .map(entity -> QuotaReservation.restore(entity.bookingId, entity.playerIds, entity.slotEndsAt,
                        QuotaReservation.Status.valueOf(entity.status)));
    }

    @Override
    public void save(QuotaReservation reservation) {
        QuotaReservationEntity entity = entityManager.find(QuotaReservationEntity.class, reservation.bookingId());
        if (entity == null) {
            entity = new QuotaReservationEntity();
            entity.bookingId = reservation.bookingId();
            entity.playerIds.addAll(reservation.playerIds());
            entity.slotEndsAt = reservation.slotEndsAt();
            entity.status = reservation.status().name();
            entityManager.persist(entity);
        } else {
            entity.status = reservation.status().name();
        }
    }
}
