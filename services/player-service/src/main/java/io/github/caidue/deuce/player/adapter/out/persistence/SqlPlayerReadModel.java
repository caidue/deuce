package io.github.caidue.deuce.player.adapter.out.persistence;

import io.github.caidue.deuce.player.application.query.port.PlayerReadModel;
import io.github.caidue.deuce.player.application.query.view.PlayerView;
import io.github.caidue.deuce.player.application.query.view.QuotaReservationView;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

/**
 * Read side: plain SQL into views. The membership limits mirror the Membership enum of the domain, open bookings
 * mirror QuotaReservation.counts.
 */
@ApplicationScoped
class SqlPlayerReadModel implements PlayerReadModel {

    private static final String PLAYERS = """
            SELECT p.id, p.name, p.membership, p.rating,
                   CASE p.membership WHEN 'MEMBER' THEN 3 WHEN 'GUEST' THEN 1 ELSE 0 END AS max_open,
                   (SELECT count(*) FROM quota_reservation r
                    JOIN quota_reservation_player rp ON rp.booking_id = r.booking_id
                    WHERE rp.player_id = p.id AND r.status = 'ACTIVE' AND r.slot_ends_at > ?) AS open
            FROM player p
            """;

    private static final String RESERVATION = """
            SELECT r.booking_id, r.status, array_agg(rp.player_id ORDER BY rp.position) AS players
            FROM quota_reservation r JOIN quota_reservation_player rp ON rp.booking_id = r.booking_id
            WHERE r.booking_id = ?
            GROUP BY r.booking_id, r.status
            """;

    private final DataSource dataSource;

    SqlPlayerReadModel(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<PlayerView> players(Instant now) {
        return query(PLAYERS + " ORDER BY p.id", now, null);
    }

    @Override
    public Optional<PlayerView> player(String playerId, Instant now) {
        return query(PLAYERS + " WHERE p.id = ?", now, playerId).stream().findFirst();
    }

    private List<PlayerView> query(String sql, Instant now, String playerId) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, now.atOffset(ZoneOffset.UTC));
            if (playerId != null) {
                statement.setString(2, playerId);
            }
            try (ResultSet rows = statement.executeQuery()) {
                List<PlayerView> players = new ArrayList<>();
                while (rows.next()) {
                    players.add(new PlayerView(rows.getString("id"), rows.getString("name"),
                            rows.getString("membership"), rows.getInt("rating"), rows.getInt("max_open"),
                            rows.getInt("open")));
                }
                return players;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }

    @Override
    public Optional<QuotaReservationView> reservation(UUID bookingId) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(RESERVATION)) {
            statement.setObject(1, bookingId);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                Array players = rows.getArray("players");
                return Optional.of(new QuotaReservationView(rows.getObject("booking_id", UUID.class),
                        List.of((String[]) players.getArray()), rows.getString("status")));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }
}
