package io.github.caidue.deuce.notification.application.command;

import io.github.caidue.deuce.notification.application.command.port.NotificationRepository;
import io.github.caidue.deuce.notification.application.command.port.PlayerMessenger;
import io.github.caidue.deuce.notification.domain.Notification;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/** Tells the player their lesson is failed (ADR 0018, ADR 0020). */
@ApplicationScoped
public class NotifyLessonFailedUseCase {

    private final NotificationRepository notifications;
    private final PlayerMessenger messenger;
    private final Clock clock;

    NotifyLessonFailedUseCase(NotificationRepository notifications, PlayerMessenger messenger, Clock clock) {
        this.notifications = notifications;
        this.messenger = messenger;
        this.clock = clock;
    }

    @Transactional
    public void handle(NotifyLessonFailedCommand command) {
        Notification notification = Notification.lessonFailed(command.playerId(), command.lessonId(), command.coachName(), command.startsAt(),
                command.reason(), clock.instant());
        notifications.add(notification);
        messenger.send(notification);
    }
}
