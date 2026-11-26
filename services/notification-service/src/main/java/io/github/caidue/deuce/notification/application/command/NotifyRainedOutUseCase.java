package io.github.caidue.deuce.notification.application.command;

import io.github.caidue.deuce.notification.application.command.port.NotificationRepository;
import io.github.caidue.deuce.notification.application.command.port.PlayerMessenger;
import io.github.caidue.deuce.notification.domain.Notification;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/** Tells every player of a rained-out booking that they wait for an indoor court. */
@ApplicationScoped
public class NotifyRainedOutUseCase {

    private final NotificationRepository notifications;
    private final PlayerMessenger messenger;
    private final Clock clock;

    NotifyRainedOutUseCase(NotificationRepository notifications, PlayerMessenger messenger, Clock clock) {
        this.notifications = notifications;
        this.messenger = messenger;
        this.clock = clock;
    }

    @Transactional
    public void handle(NotifyRainedOutCommand command) {
        for (String playerId : command.playerIds()) {
            Notification notification = Notification.rainedOut(playerId, command.bookingId(), command.courtId(), command.startsAt(), clock.instant());
            notifications.add(notification);
            messenger.send(notification);
        }
    }
}
