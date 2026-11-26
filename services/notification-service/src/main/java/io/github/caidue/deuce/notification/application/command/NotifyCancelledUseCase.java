package io.github.caidue.deuce.notification.application.command;

import io.github.caidue.deuce.notification.application.command.port.NotificationRepository;
import io.github.caidue.deuce.notification.application.command.port.PlayerMessenger;
import io.github.caidue.deuce.notification.domain.Notification;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/** Tells every player of a cancelled booking. */
@ApplicationScoped
public class NotifyCancelledUseCase {

    private final NotificationRepository notifications;
    private final PlayerMessenger messenger;
    private final Clock clock;

    NotifyCancelledUseCase(NotificationRepository notifications, PlayerMessenger messenger, Clock clock) {
        this.notifications = notifications;
        this.messenger = messenger;
        this.clock = clock;
    }

    @Transactional
    public void handle(NotifyCancelledCommand command) {
        for (String playerId : command.playerIds()) {
            Notification notification = Notification.cancelled(playerId, command.bookingId(), command.courtId(), command.startsAt(),
                    command.rainedOut(), clock.instant());
            notifications.add(notification);
            messenger.send(notification);
        }
    }
}
