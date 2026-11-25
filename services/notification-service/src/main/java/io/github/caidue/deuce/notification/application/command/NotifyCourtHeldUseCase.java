package io.github.caidue.deuce.notification.application.command;

import io.github.caidue.deuce.notification.application.command.port.NotificationRepository;
import io.github.caidue.deuce.notification.application.command.port.PlayerMessenger;
import io.github.caidue.deuce.notification.domain.Notification;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/** Tells a player that a court is held for them and until when they can confirm. */
@ApplicationScoped
public class NotifyCourtHeldUseCase {

    private final NotificationRepository notifications;
    private final PlayerMessenger messenger;
    private final Clock clock;

    NotifyCourtHeldUseCase(NotificationRepository notifications, PlayerMessenger messenger, Clock clock) {
        this.notifications = notifications;
        this.messenger = messenger;
        this.clock = clock;
    }

    @Transactional
    public void handle(NotifyCourtHeldCommand command) {
        Notification notification = Notification.courtHeld(command.playerId(), command.bookingId(), command.courtId(),
                command.startsAt(), command.holdExpiresAt(), clock.instant());
        notifications.add(notification);
        messenger.send(notification);
    }
}
