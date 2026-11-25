package io.github.caidue.deuce.notification.adapter.in.rest;

import io.github.caidue.deuce.notification.application.query.ListNotificationsQuery;
import io.github.caidue.deuce.notification.application.query.ListNotificationsQueryHandler;
import io.github.caidue.deuce.notification.application.query.view.NotificationView;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import java.util.List;

@Path("/notifications")
public class NotificationResource {

    private final ListNotificationsQueryHandler listNotifications;

    NotificationResource(ListNotificationsQueryHandler listNotifications) {
        this.listNotifications = listNotifications;
    }

    @GET
    public List<NotificationView> list(@QueryParam("playerId") String playerId) {
        if (playerId == null || playerId.isBlank()) {
            throw new BadRequestException("playerId is required");
        }
        return listNotifications.handle(new ListNotificationsQuery(playerId));
    }
}
