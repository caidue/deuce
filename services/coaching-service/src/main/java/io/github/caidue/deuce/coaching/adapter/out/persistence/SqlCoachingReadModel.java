package io.github.caidue.deuce.coaching.adapter.out.persistence;

import io.github.caidue.deuce.coaching.application.query.port.CoachingReadModel;
import io.github.caidue.deuce.coaching.application.query.view.CoachView;
import io.github.caidue.deuce.coaching.application.query.view.LessonView;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

/** Read side: plain SQL into views (ADR 0007). */
@ApplicationScoped
class SqlCoachingReadModel implements CoachingReadModel {

    private final DataSource dataSource;

    SqlCoachingReadModel(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<CoachView> coaches() {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT id, name, lesson_price_cents, court_fee_cents FROM coach ORDER BY name");
                ResultSet rows = select.executeQuery()) {
            List<CoachView> coaches = new ArrayList<>();
            while (rows.next()) {
                coaches.add(new CoachView(rows.getString("id"), rows.getString("name"),
                        rows.getLong("lesson_price_cents"), rows.getLong("court_fee_cents")));
            }
            return coaches;
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }

    @Override
    public Optional<LessonView> lesson(UUID lessonId) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement("""
                        SELECT id, coach_id, player_id, court_id, starts_at, price_cents, court_fee_cents, status,
                               booking_id, failure_reason, cancellation_fee_cents
                        FROM lesson WHERE id = ?
                        """)) {
            select.setObject(1, lessonId);
            try (ResultSet rows = select.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                return Optional.of(new LessonView(rows.getObject("id", UUID.class), rows.getString("coach_id"),
                        rows.getString("player_id"), rows.getString("court_id"),
                        rows.getObject("starts_at", OffsetDateTime.class).toInstant(), rows.getLong("price_cents"),
                        rows.getLong("court_fee_cents"), rows.getString("status"),
                        rows.getObject("booking_id", UUID.class), rows.getString("failure_reason"),
                        rows.getLong("cancellation_fee_cents")));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }
}
