package io.github.caidue.deuce.notification.adapter.out.persistence;

import io.github.caidue.deuce.notification.application.query.port.NotificationReadModel;
import io.github.caidue.deuce.notification.application.query.view.NotificationView;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;

@ApplicationScoped
class SqlNotificationReadModel implements NotificationReadModel {

    private static final String FOR_PLAYER = """
            SELECT id, booking_id, tournament_id, lesson_id, kind, text, created_at
            FROM notification
            WHERE player_id = ?
            ORDER BY created_at DESC
            """;

    private final DataSource dataSource;

    SqlNotificationReadModel(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<NotificationView> forPlayer(String playerId) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(FOR_PLAYER)) {
            statement.setString(1, playerId);
            List<NotificationView> views = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    views.add(new NotificationView(rows.getObject("id", UUID.class),
                            rows.getObject("booking_id", UUID.class), rows.getObject("tournament_id", UUID.class),
                            rows.getObject("lesson_id", UUID.class),
                            rows.getString("kind"), rows.getString("text"),
                            rows.getObject("created_at", OffsetDateTime.class).toInstant()));
                }
            }
            return views;
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }
}
