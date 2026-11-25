package io.github.caidue.deuce.notification.application.command.port;

import io.github.caidue.deuce.notification.domain.Notification;

public interface NotificationRepository {

    void add(Notification notification);
}
