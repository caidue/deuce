package io.github.caidue.deuce.lab.adapter.out.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lab.application.command.port.BoardLog;
import io.github.caidue.deuce.lab.application.command.port.TournamentDesk;
import io.github.caidue.deuce.lab.application.query.view.BoardView;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import javax.sql.DataSource;

/** The entry lists of tournament runs as JSON rows (ADR 0020); the read model turns them back into views. */
@ApplicationScoped
class SqlBoardLog implements BoardLog {

    private final DataSource dataSource;
    private final ObjectMapper json;

    SqlBoardLog(DataSource dataSource, ObjectMapper json) {
        this.dataSource = dataSource;
        this.json = json;
    }

    @Override
    @Transactional
    public void record(UUID runId, TournamentDesk.Board board, String playerId, String change, Instant at) {
        BoardView view = new BoardView(board.name(), board.drawSize(),
                board.draw().stream().map(p -> new BoardView.Place(p.playerId(), p.rating())).toList(),
                board.waitlist().stream().map(p -> new BoardView.Place(p.playerId(), p.rating())).toList(),
                playerId, change, at);
        try (Connection connection = dataSource.getConnection();
                PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO run_board (run_id, recorded_at, board) VALUES (?, ?, ?::jsonb)")) {
            insert.setObject(1, runId);
            insert.setObject(2, at.atOffset(ZoneOffset.UTC));
            insert.setString(3, json.writeValueAsString(view));
            insert.executeUpdate();
        } catch (SQLException | JsonProcessingException e) {
            throw new IllegalStateException("Could not record a board of run " + runId, e);
        }
    }
}
