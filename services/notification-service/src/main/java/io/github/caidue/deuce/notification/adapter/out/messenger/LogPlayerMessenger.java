package io.github.caidue.deuce.notification.adapter.out.messenger;

import io.github.caidue.deuce.notification.application.command.port.PlayerMessenger;
import io.github.caidue.deuce.notification.domain.Notification;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

/** Simulated delivery: writes the message to the log. */
@ApplicationScoped
class LogPlayerMessenger implements PlayerMessenger {

    private static final Logger LOG = Logger.getLogger(LogPlayerMessenger.class);

    @Override
    public void send(Notification notification) {
        LOG.infof("To player %s: %s", notification.playerId(), notification.text());
    }
}
