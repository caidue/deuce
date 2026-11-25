package io.github.caidue.deuce.booking.adapter.out.persistence;

import io.github.caidue.deuce.booking.application.query.port.BookingReadModel;
import io.github.caidue.deuce.booking.application.query.view.BookingView;
import io.github.caidue.deuce.booking.application.query.view.CourtAvailabilityView;
import io.github.caidue.deuce.booking.application.query.view.CourtView;
import io.github.caidue.deuce.booking.application.query.view.DoublesBookingView;
import io.github.caidue.deuce.booking.application.query.view.SlotView;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

/** Read side (ADR 0007): plain SQL straight into views, no entities, no domain objects. */
@ApplicationScoped
class SqlBookingReadModel implements BookingReadModel {

    private static final String COURTS = """
            SELECT id, name, sport, surface, indoor, opens_at, closes_at, time_zone, price_cents
            FROM court
            ORDER BY id
            """;

    /** One row per hourly slot of the day in the court's time zone, with the slot's current status. */
    private static final String AVAILABILITY = """
            SELECT s.starts_at,
                   s.starts_at + interval '1 hour' AS ends_at,
                   CASE
                       WHEN EXISTS (SELECT 1 FROM booking b
                                    WHERE b.court_id = c.id AND b.starts_at = s.starts_at
                                      AND b.status = 'CONFIRMED') THEN 'BOOKED'
                       WHEN EXISTS (SELECT 1 FROM booking b
                                    WHERE b.court_id = c.id AND b.starts_at = s.starts_at
                                      AND b.status = 'HELD' AND b.hold_expires_at > now()) THEN 'HELD'
                       ELSE 'FREE'
                   END AS status
            FROM court c
            CROSS JOIN LATERAL generate_series(
                    (?::date + c.opens_at) AT TIME ZONE c.time_zone,
                    (?::date + c.closes_at) AT TIME ZONE c.time_zone - interval '1 hour',
                    interval '1 hour') AS s(starts_at)
            WHERE c.id = ?
            ORDER BY s.starts_at
            """;

    private static final String BOOKING = """
            SELECT id, court_id, player_id, starts_at,
                   starts_at + interval '1 hour' AS ends_at,
                   CASE WHEN status = 'HELD' AND hold_expires_at <= now() THEN 'EXPIRED' ELSE status END AS status,
                   hold_expires_at
            FROM booking
            WHERE id = ?
            """;

    private static final String DOUBLES_BOOKING = """
            SELECT b.id, b.saga_type, b.court_id, b.starts_at, b.starts_at + interval '1 hour' AS ends_at,
                   b.price_cents, b.failure_reason, b.hold_expires_at,
                   CASE b.status WHEN 'HELD' THEN 'PENDING' WHEN 'CONFIRMED' THEN 'CONFIRMED' ELSE 'FAILED' END AS status,
                   array_agg(p.player_id ORDER BY p.position) AS players
            FROM booking b JOIN booking_player p ON p.booking_id = b.id
            WHERE b.id = ? AND b.kind = 'DOUBLES'
            GROUP BY b.id
            """;

    private final DataSource dataSource;

    SqlBookingReadModel(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<CourtView> courts() {
        return query(COURTS, statement -> {}, rows -> {
            List<CourtView> courts = new ArrayList<>();
            while (rows.next()) {
                courts.add(new CourtView(
                        rows.getString("id"), rows.getString("name"), rows.getString("sport"),
                        rows.getString("surface"), rows.getBoolean("indoor"),
                        rows.getObject("opens_at", LocalTime.class), rows.getObject("closes_at", LocalTime.class),
                        rows.getString("time_zone"), rows.getLong("price_cents")));
            }
            return courts;
        });
    }

    @Override
    public Optional<CourtAvailabilityView> availability(String courtId, LocalDate date) {
        List<SlotView> slots = query(AVAILABILITY, statement -> {
            statement.setObject(1, date);
            statement.setObject(2, date);
            statement.setString(3, courtId);
        }, rows -> {
            List<SlotView> result = new ArrayList<>();
            while (rows.next()) {
                result.add(new SlotView(instant(rows, "starts_at"), instant(rows, "ends_at"),
                        SlotView.Status.valueOf(rows.getString("status"))));
            }
            return result;
        });
        return slots.isEmpty() ? Optional.empty() : Optional.of(new CourtAvailabilityView(courtId, date, slots));
    }

    @Override
    public Optional<BookingView> booking(UUID id) {
        return query(BOOKING, statement -> statement.setObject(1, id), rows -> rows.next()
                ? Optional.of(new BookingView(
                        rows.getObject("id", UUID.class), rows.getString("court_id"), rows.getString("player_id"),
                        instant(rows, "starts_at"), instant(rows, "ends_at"), rows.getString("status"),
                        instant(rows, "hold_expires_at")))
                : Optional.empty());
    }

    @Override
    public Optional<DoublesBookingView> doublesBooking(UUID id) {
        return query(DOUBLES_BOOKING, statement -> statement.setObject(1, id), rows -> rows.next()
                ? Optional.of(new DoublesBookingView(
                        rows.getObject("id", UUID.class), rows.getString("saga_type"), rows.getString("court_id"),
                        instant(rows, "starts_at"), instant(rows, "ends_at"),
                        List.of((String[]) rows.getArray("players").getArray()), rows.getLong("price_cents"),
                        rows.getString("status"), rows.getString("failure_reason"), instant(rows, "hold_expires_at")))
                : Optional.empty());
    }

    private static Instant instant(ResultSet rows, String column) throws SQLException {
        return rows.getObject(column, OffsetDateTime.class).toInstant();
    }

    private <T> T query(String sql, Parameters parameters, Rows<T> rows) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            parameters.set(statement);
            try (ResultSet result = statement.executeQuery()) {
                return rows.read(result);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }

    @FunctionalInterface
    private interface Parameters {
        void set(PreparedStatement statement) throws SQLException;
    }

    @FunctionalInterface
    private interface Rows<T> {
        T read(ResultSet rows) throws SQLException;
    }
}
