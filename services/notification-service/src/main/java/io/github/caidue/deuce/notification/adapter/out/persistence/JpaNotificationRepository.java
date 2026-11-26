package io.github.caidue.deuce.notification.adapter.out.persistence;

import io.github.caidue.deuce.notification.application.command.port.NotificationRepository;
import io.github.caidue.deuce.notification.domain.Notification;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;

@ApplicationScoped
class JpaNotificationRepository implements NotificationRepository {

    private final EntityManager entityManager;

    JpaNotificationRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public void add(Notification notification) {
        NotificationEntity entity = new NotificationEntity();
        entity.id = notification.id();
        entity.playerId = notification.playerId();
        entity.bookingId = notification.bookingId();
        entity.tournamentId = notification.tournamentId();
        entity.lessonId = notification.lessonId();
        entity.kind = notification.kind().name();
        entity.text = notification.text();
        entity.createdAt = notification.createdAt();
        entityManager.persist(entity);
    }
}
