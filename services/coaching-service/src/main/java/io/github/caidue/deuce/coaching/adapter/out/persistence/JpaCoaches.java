package io.github.caidue.deuce.coaching.adapter.out.persistence;

import io.github.caidue.deuce.coaching.application.command.port.Coaches;
import io.github.caidue.deuce.coaching.domain.Coach;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.Optional;

@ApplicationScoped
class JpaCoaches implements Coaches {

    private final EntityManager entityManager;

    JpaCoaches(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Optional<Coach> lock(String coachId) {
        return Optional.ofNullable(entityManager.find(CoachEntity.class, coachId, LockModeType.PESSIMISTIC_WRITE))
                .map(c -> new Coach(c.id, c.name, c.lessonPriceCents, c.courtFeeCents));
    }

    @Override
    public Optional<Coach> find(String coachId) {
        return Optional.ofNullable(entityManager.find(CoachEntity.class, coachId))
                .map(c -> new Coach(c.id, c.name, c.lessonPriceCents, c.courtFeeCents));
    }

    @Override
    public void register(Coach coach) {
        CoachEntity entity = entityManager.find(CoachEntity.class, coach.id());
        boolean isNew = entity == null;
        if (isNew) {
            entity = new CoachEntity();
            entity.id = coach.id();
        }
        entity.name = coach.name();
        entity.lessonPriceCents = coach.lessonPriceCents();
        entity.courtFeeCents = coach.courtFeeCents();
        if (isNew) {
            entityManager.persist(entity);
        }
    }
}
