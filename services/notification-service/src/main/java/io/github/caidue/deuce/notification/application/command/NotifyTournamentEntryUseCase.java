package io.github.caidue.deuce.notification.application.command;

import io.github.caidue.deuce.notification.application.command.port.NotificationRepository;
import io.github.caidue.deuce.notification.application.command.port.PlayerMessenger;
import io.github.caidue.deuce.notification.domain.Notification;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/** Tells a player where they stand on a tournament's entry list after it changed (ADR 0017). */
@ApplicationScoped
public class NotifyTournamentEntryUseCase {

    private final NotificationRepository notifications;
    private final PlayerMessenger messenger;
    private final Clock clock;

    NotifyTournamentEntryUseCase(NotificationRepository notifications, PlayerMessenger messenger, Clock clock) {
        this.notifications = notifications;
        this.messenger = messenger;
        this.clock = clock;
    }

    @Transactional
    public void handle(NotifyTournamentEntryCommand command) {
        Notification notification = Notification.tournamentEntry(command.playerId(), command.tournamentId(),
                command.tournamentName(), command.entry(), command.position(), clock.instant());
        notifications.add(notification);
        messenger.send(notification);
    }
}
