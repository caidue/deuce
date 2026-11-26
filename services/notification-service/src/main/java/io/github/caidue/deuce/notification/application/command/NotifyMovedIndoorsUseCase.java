package io.github.caidue.deuce.notification.application.command;

import io.github.caidue.deuce.notification.application.command.port.NotificationRepository;
import io.github.caidue.deuce.notification.application.command.port.PlayerMessenger;
import io.github.caidue.deuce.notification.domain.Notification;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/** Tells every player that their rained-out booking moved to an indoor court. */
@ApplicationScoped
public class NotifyMovedIndoorsUseCase {

    private final NotificationRepository notifications;
    private final PlayerMessenger messenger;
    private final Clock clock;

    NotifyMovedIndoorsUseCase(NotificationRepository notifications, PlayerMessenger messenger, Clock clock) {
        this.notifications = notifications;
        this.messenger = messenger;
        this.clock = clock;
    }

    @Transactional
    public void handle(NotifyMovedIndoorsCommand command) {
        for (String playerId : command.playerIds()) {
            Notification notification = Notification.movedIndoors(playerId, command.bookingId(), command.fromCourtId(), command.courtId(),
                    command.startsAt(), clock.instant());
            notifications.add(notification);
            messenger.send(notification);
        }
    }
}
