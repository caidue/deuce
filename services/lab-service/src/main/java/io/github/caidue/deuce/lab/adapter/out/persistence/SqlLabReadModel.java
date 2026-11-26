package io.github.caidue.deuce.lab.adapter.out.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lab.application.query.port.LabReadModel;
import io.github.caidue.deuce.lab.application.query.view.BoardView;
import io.github.caidue.deuce.lab.application.query.view.ComparisonRow;
import io.github.caidue.deuce.lab.application.query.view.RunView;
import io.github.caidue.deuce.lab.application.query.view.RunView.FaultView;
import io.github.caidue.deuce.lab.application.query.view.RunView.InvariantView;
import io.github.caidue.deuce.lab.application.query.view.RunView.MetricsView;
import io.github.caidue.deuce.lab.application.query.view.StepView;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

/** Read side: plain SQL into views (ADR 0007). */
@ApplicationScoped
class SqlLabReadModel implements LabReadModel {

    private static final TypeReference<List<InvariantView>> CHECKS = new TypeReference<>() {};
    private static final String RUNS = "SELECT * FROM lab_run ORDER BY requested_at DESC LIMIT ?";
    private static final String RUN = "SELECT * FROM lab_run WHERE id = ?";

    private static final String COMPARISON = """
            SELECT saga_type, scenario, count(*) AS runs,
                   percentile_cont(0.5) WITHIN GROUP (ORDER BY latency_ms) AS latency,
                   percentile_cont(0.5) WITHIN GROUP (ORDER BY inconsistency_ms) AS window_ms,
                   percentile_cont(0.5) WITHIN GROUP (ORDER BY steps) AS steps,
                   percentile_cont(0.5) WITHIN GROUP (ORDER BY compensations) AS compensations,
                   count(*) FILTER (WHERE outcome = 'CONFIRMED') AS confirmed,
                   count(*) FILTER (WHERE outcome = 'FAILED') AS failed,
                   count(*) FILTER (WHERE invariants LIKE '%"holds":false%') AS broken
            FROM lab_run WHERE status = 'FINISHED'
              AND saga_type NOT IN ('lesson', 'tournament')   -- the comparison is of the eight doubles variants
            GROUP BY saga_type, scenario ORDER BY saga_type, scenario
            """;

    private final DataSource dataSource;
    private final ObjectMapper json;

    SqlLabReadModel(DataSource dataSource, ObjectMapper json) {
        this.dataSource = dataSource;
        this.json = json;
    }

    @Override
    public List<RunView> runs(int limit) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(RUNS)) {
            select.setInt(1, limit);
            try (ResultSet rows = select.executeQuery()) {
                List<RunView> runs = new ArrayList<>();
                while (rows.next()) {
                    runs.add(run(rows));
                }
                return runs;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }

    @Override
    public Optional<RunView> run(UUID runId) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(RUN)) {
            select.setObject(1, runId);
            try (ResultSet rows = select.executeQuery()) {
                return rows.next() ? Optional.of(run(rows)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }

    @Override
    public List<BoardView> boards(UUID runId) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT board FROM run_board WHERE run_id = ? ORDER BY seq")) {
            select.setObject(1, runId);
            try (ResultSet rows = select.executeQuery()) {
                List<BoardView> boards = new ArrayList<>();
                while (rows.next()) {
                    boards.add(json.readValue(rows.getString("board"), BoardView.class));
                }
                return boards;
            }
        } catch (SQLException | JsonProcessingException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }

    @Override
    public List<StepView> steps(UUID sagaId) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(SqlSagaStepRepository.FOR_SAGA)) {
            select.setObject(1, sagaId);
            try (ResultSet rows = select.executeQuery()) {
                List<StepView> steps = new ArrayList<>();
                while (rows.next()) {
                    long amount = rows.getLong("amount_cents");
                    Long amountCents = rows.wasNull() ? null : amount;
                    steps.add(new StepView(rows.getObject("step_id", UUID.class), rows.getObject("saga_id", UUID.class),
                            rows.getString("saga_type"), rows.getString("service"), rows.getString("step"),
                            rows.getBoolean("compensation"), rows.getBoolean("rejected"), rows.getString("reason"),
                            rows.getString("player_id"), amountCents, instant(rows, "occurred_at")));
                }
                return steps;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }

    @Override
    public List<ComparisonRow> comparison() {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(COMPARISON);
                ResultSet rows = select.executeQuery()) {
            List<ComparisonRow> comparison = new ArrayList<>();
            while (rows.next()) {
                comparison.add(new ComparisonRow(rows.getString("saga_type"), rows.getString("scenario"),
                        rows.getInt("runs"), Math.round(rows.getDouble("latency")), Math.round(rows.getDouble("window_ms")),
                        Math.round(rows.getDouble("steps")), Math.round(rows.getDouble("compensations")),
                        rows.getInt("confirmed"), rows.getInt("failed"), rows.getInt("broken")));
            }
            return comparison;
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }

    private RunView run(ResultSet rows) throws SQLException {
        long latency = rows.getLong("latency_ms");
        MetricsView metrics = rows.wasNull() ? null : new MetricsView(latency, rows.getLong("inconsistency_ms"),
                rows.getLong("settled_ms"), rows.getInt("steps"), rows.getInt("compensations"), rows.getInt("services"));
        return new RunView(rows.getObject("id", UUID.class), rows.getString("scenario"), rows.getString("saga_type"),
                rows.getString("status"), instant(rows, "requested_at"), rows.getObject("booking_id", UUID.class),
                instant(rows, "started_at"), instant(rows, "finished_at"), rows.getString("outcome"),
                rows.getString("failure_reason"), rows.getString("error"), checks(rows.getString("invariants")), metrics,
                faults(rows));
    }

    private static List<FaultView> faults(ResultSet rows) throws SQLException {
        String kind = rows.getString("fault_kind");
        if (kind == null) {
            return List.of();
        }
        return List.of(new FaultView(rows.getString("fault_link"), kind, rows.getInt("fault_millis"),
                instant(rows, "fault_started_at"), instant(rows, "fault_ended_at")));
    }

    private List<InvariantView> checks(String value) {
        try {
            return json.readValue(value, CHECKS);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Instant instant(ResultSet rows, String column) throws SQLException {
        OffsetDateTime value = rows.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
