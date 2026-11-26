package io.github.caidue.deuce.coaching.adapter.out.persistence;

import io.github.caidue.deuce.coaching.application.command.port.Lessons;
import io.github.caidue.deuce.coaching.domain.Lesson;
import io.github.caidue.deuce.coaching.domain.LessonStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
class JpaLessons implements Lessons {

    private final EntityManager entityManager;
    private final Clock clock;

    JpaLessons(EntityManager entityManager, Clock clock) {
        this.entityManager = entityManager;
        this.clock = clock;
    }

    @Override
    public void add(Lesson lesson) {
        LessonEntity entity = new LessonEntity();
        entity.id = lesson.id();
        entity.coachId = lesson.coachId();
        entity.playerId = lesson.playerId();
        entity.courtId = lesson.courtId();
        entity.startsAt = lesson.startsAt();
        entity.priceCents = lesson.priceCents();
        entity.courtFeeCents = lesson.courtFeeCents();
        entity.createdAt = clock.instant();
        copy(lesson, entity);
        entityManager.persist(entity);
    }

    @Override
    public Optional<Lesson> find(UUID lessonId) {
        return Optional.ofNullable(entityManager.find(LessonEntity.class, lessonId)).map(JpaLessons::toDomain);
    }

    @Override
    public Optional<Lesson> lock(UUID lessonId) {
        return Optional.ofNullable(entityManager.find(LessonEntity.class, lessonId, LockModeType.PESSIMISTIC_WRITE))
                .map(JpaLessons::toDomain);
    }

    @Override
    public List<Lesson> cancelledBefore(Instant before) {
        return entityManager.createQuery(
                        "select l from LessonEntity l where l.status = 'CANCELLED' and l.cancelledAt < :before",
                        LessonEntity.class)
                .setParameter("before", before)
                .getResultStream().map(JpaLessons::toDomain).toList();
    }

    private static Lesson toDomain(LessonEntity e) {
        return Lesson.restore(e.id, e.coachId, e.playerId, e.courtId, e.startsAt, e.priceCents, e.courtFeeCents,
                LessonStatus.valueOf(e.status), e.bookingId, e.failureReason, e.cancelledAt, e.cancellationFeeCents);
    }

    @Override
    public boolean coachTeaches(String coachId, Instant startsAt) {
        return entityManager.createQuery("""
                        select count(l) from LessonEntity l
                        where l.coachId = :coach and l.startsAt = :startsAt and l.status not in ('FAILED', 'CANCELLED', 'REFUNDED')
                        """, Long.class)
                .setParameter("coach", coachId)
                .setParameter("startsAt", startsAt)
                .getSingleResult() > 0;
    }

    @Override
    public void save(Lesson lesson) {
        copy(lesson, entityManager.find(LessonEntity.class, lesson.id()));
    }

    private static void copy(Lesson lesson, LessonEntity entity) {
        entity.status = lesson.status().name();
        entity.bookingId = lesson.bookingId();
        entity.failureReason = lesson.failureReason();
        entity.cancelledAt = lesson.cancelledAt();
        entity.cancellationFeeCents = lesson.cancellationFeeCents();
    }
}
