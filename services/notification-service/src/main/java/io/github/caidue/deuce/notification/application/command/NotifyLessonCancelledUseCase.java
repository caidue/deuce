package io.github.caidue.deuce.notification.application.command;

import io.github.caidue.deuce.notification.application.command.port.NotificationRepository;
import io.github.caidue.deuce.notification.application.command.port.PlayerMessenger;
import io.github.caidue.deuce.notification.domain.Notification;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/** Tells the player their lesson is cancelled and the money comes back (ADR 0021). */
@ApplicationScoped
public class NotifyLessonCancelledUseCase {

    private final NotificationRepository notifications;
    private final PlayerMessenger messenger;
    private final Clock clock;

    NotifyLessonCancelledUseCase(NotificationRepository notifications, PlayerMessenger messenger, Clock clock) {
        this.notifications = notifications;
        this.messenger = messenger;
        this.clock = clock;
    }

    @Transactional
    public void handle(NotifyLessonCancelledCommand command) {
        Notification notification = Notification.lessonCancelled(command.playerId(), command.lessonId(),
                command.coachName(), command.startsAt(), command.refundCents(), command.feeCents(), clock.instant());
        notifications.add(notification);
        messenger.send(notification);
    }
}
