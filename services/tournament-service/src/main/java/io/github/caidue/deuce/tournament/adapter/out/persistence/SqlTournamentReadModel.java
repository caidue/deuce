package io.github.caidue.deuce.tournament.adapter.out.persistence;

import io.github.caidue.deuce.tournament.application.query.port.TournamentReadModel;
import io.github.caidue.deuce.tournament.application.query.view.EntryListView;
import io.github.caidue.deuce.tournament.application.query.view.EntryView;
import io.github.caidue.deuce.tournament.application.query.view.RankedEntryView;
import io.github.caidue.deuce.tournament.application.query.view.TournamentView;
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

/** Read side: plain SQL into views (ADR 0007). The order mirrors EntryList.RANKING: rating, then entry order. */
@ApplicationScoped
class SqlTournamentReadModel implements TournamentReadModel {

    private static final String TOURNAMENTS = """
            SELECT t.id, t.name, t.starts_at, t.draw_size, t.entries_close_at,
                   (SELECT count(*) FROM entry e WHERE e.tournament_id = t.id AND e.withdrawn_at IS NULL) AS entries
            FROM tournament t
            """;

    private static final String ACTIVE_ENTRIES = """
            SELECT player_id, rating FROM entry
            WHERE tournament_id = ? AND withdrawn_at IS NULL
            ORDER BY rating DESC, sequence
            """;

    private static final String RANK = """
            SELECT rating, rank FROM (
                SELECT player_id, rating, row_number() OVER (ORDER BY rating DESC, sequence) AS rank
                FROM entry WHERE tournament_id = ? AND withdrawn_at IS NULL) ranked
            WHERE player_id = ?
            """;

    private static final String LAST_WITHDRAWN = """
            SELECT rating FROM entry WHERE tournament_id = ? AND player_id = ? AND withdrawn_at IS NOT NULL
            ORDER BY sequence DESC LIMIT 1
            """;

    private final DataSource dataSource;

    SqlTournamentReadModel(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<TournamentView> tournaments() {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(TOURNAMENTS + " ORDER BY t.starts_at, t.created_at");
                ResultSet rows = select.executeQuery()) {
            List<TournamentView> tournaments = new ArrayList<>();
            while (rows.next()) {
                tournaments.add(tournament(rows));
            }
            return tournaments;
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }

    @Override
    public Optional<EntryListView> entryList(UUID tournamentId) {
        try (Connection connection = dataSource.getConnection()) {
            Optional<TournamentView> tournament = tournament(connection, tournamentId);
            if (tournament.isEmpty()) {
                return Optional.empty();
            }
            List<RankedEntryView> ranked = new ArrayList<>();
            try (PreparedStatement select = connection.prepareStatement(ACTIVE_ENTRIES)) {
                select.setObject(1, tournamentId);
                try (ResultSet rows = select.executeQuery()) {
                    while (rows.next()) {
                        ranked.add(new RankedEntryView(rows.getString("player_id"), rows.getInt("rating")));
                    }
                }
            }
            return Optional.of(EntryListView.of(tournament.get(), ranked));
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }

    @Override
    public Optional<EntryView> entry(UUID tournamentId, String playerId) {
        try (Connection connection = dataSource.getConnection()) {
            Optional<TournamentView> tournament = tournament(connection, tournamentId);
            if (tournament.isEmpty()) {
                return Optional.empty();
            }
            try (PreparedStatement select = connection.prepareStatement(RANK)) {
                select.setObject(1, tournamentId);
                select.setString(2, playerId);
                try (ResultSet rows = select.executeQuery()) {
                    if (rows.next()) {
                        return Optional.of(EntryView.ranked(playerId, rows.getInt("rating"), rows.getInt("rank"),
                                tournament.get().drawSize()));
                    }
                }
            }
            try (PreparedStatement select = connection.prepareStatement(LAST_WITHDRAWN)) {
                select.setObject(1, tournamentId);
                select.setString(2, playerId);
                try (ResultSet rows = select.executeQuery()) {
                    return rows.next() ? Optional.of(EntryView.withdrawn(playerId, rows.getInt("rating"))) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }

    private static Optional<TournamentView> tournament(Connection connection, UUID tournamentId) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement(TOURNAMENTS + " WHERE t.id = ?")) {
            select.setObject(1, tournamentId);
            try (ResultSet rows = select.executeQuery()) {
                return rows.next() ? Optional.of(tournament(rows)) : Optional.empty();
            }
        }
    }

    private static TournamentView tournament(ResultSet rows) throws SQLException {
        return new TournamentView(rows.getObject("id", UUID.class), rows.getString("name"),
                rows.getObject("starts_at", OffsetDateTime.class).toInstant(), rows.getInt("draw_size"),
                rows.getObject("entries_close_at", OffsetDateTime.class).toInstant(), rows.getInt("entries"));
    }
}
