package io.github.caidue.deuce.notification.application.query.port;

import io.github.caidue.deuce.notification.application.query.view.NotificationView;
import java.util.List;

public interface NotificationReadModel {

    /** Newest first. */
    List<NotificationView> forPlayer(String playerId);
}
