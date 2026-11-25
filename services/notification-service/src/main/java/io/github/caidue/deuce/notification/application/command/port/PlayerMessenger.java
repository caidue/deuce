package io.github.caidue.deuce.notification.application.command.port;

import io.github.caidue.deuce.notification.domain.Notification;

/** Delivers a notification to the player (simulated: e-mail or push in a real system). */
public interface PlayerMessenger {

    void send(Notification notification);
}
