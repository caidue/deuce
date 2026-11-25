package io.github.caidue.deuce.notification.application.query;

import io.github.caidue.deuce.notification.application.query.port.NotificationReadModel;
import io.github.caidue.deuce.notification.application.query.view.NotificationView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class ListNotificationsQueryHandler {

    private final NotificationReadModel readModel;

    ListNotificationsQueryHandler(NotificationReadModel readModel) {
        this.readModel = readModel;
    }

    public List<NotificationView> handle(ListNotificationsQuery query) {
        return readModel.forPlayer(query.playerId());
    }
}
