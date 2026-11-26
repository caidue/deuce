package io.github.caidue.deuce.notification.application.command;

import io.github.caidue.deuce.notification.application.command.port.NotificationRepository;
import io.github.caidue.deuce.notification.application.command.port.PlayerMessenger;
import io.github.caidue.deuce.notification.domain.Notification;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/** Tells the player their lesson is booked (ADR 0018, ADR 0020). */
@ApplicationScoped
public class NotifyLessonBookedUseCase {

    private final NotificationRepository notifications;
    private final PlayerMessenger messenger;
    private final Clock clock;

    NotifyLessonBookedUseCase(NotificationRepository notifications, PlayerMessenger messenger, Clock clock) {
        this.notifications = notifications;
        this.messenger = messenger;
        this.clock = clock;
    }

    @Transactional
    public void handle(NotifyLessonBookedCommand command) {
        Notification notification = Notification.lessonBooked(command.playerId(), command.lessonId(), command.coachName(), command.courtId(),
                command.startsAt(), command.priceCents(), clock.instant());
        notifications.add(notification);
        messenger.send(notification);
    }
}
