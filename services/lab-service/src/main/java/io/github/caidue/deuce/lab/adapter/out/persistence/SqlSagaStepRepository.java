package io.github.caidue.deuce.lab.adapter.out.persistence;

import io.github.caidue.deuce.lab.application.command.port.SagaStepRepository;
import io.github.caidue.deuce.lab.domain.SagaStep;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;

/** Steps are append-only facts, so plain SQL: insert once by step id, read in order. */
@ApplicationScoped
class SqlSagaStepRepository implements SagaStepRepository {

    private static final String INSERT = """
            INSERT INTO saga_step (step_id, saga_id, saga_type, service, step, compensation, rejected, reason,
                                   player_id, amount_cents, occurred_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (step_id) DO NOTHING
            """;

    static final String FOR_SAGA = """
            SELECT step_id, saga_id, saga_type, service, step, compensation, rejected, reason, player_id,
                   amount_cents, occurred_at
            FROM saga_step WHERE saga_id = ? ORDER BY occurred_at, received_at
            """;

    private final DataSource dataSource;

    SqlSagaStepRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    @Transactional
    public boolean addIfNew(SagaStep step) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement insert = connection.prepareStatement(INSERT)) {
            insert.setObject(1, step.stepId());
            insert.setObject(2, step.sagaId());
            insert.setString(3, step.sagaType());
            insert.setString(4, step.service());
            insert.setString(5, step.step());
            insert.setBoolean(6, step.compensation());
            insert.setBoolean(7, step.rejected());
            insert.setString(8, step.reason());
            insert.setString(9, step.playerId());
            if (step.amountCents() == null) {
                insert.setNull(10, Types.BIGINT);
            } else {
                insert.setLong(10, step.amountCents());
            }
            insert.setObject(11, step.occurredAt().atOffset(ZoneOffset.UTC));
            return insert.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new IllegalStateException("Could not store saga step " + step.stepId(), e);
        }
    }

    @Override
    @Transactional
    public List<SagaStep> forSaga(UUID sagaId) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(FOR_SAGA)) {
            select.setObject(1, sagaId);
            try (ResultSet rows = select.executeQuery()) {
                List<SagaStep> steps = new ArrayList<>();
                while (rows.next()) {
                    long amount = rows.getLong("amount_cents");
                    steps.add(new SagaStep(rows.getObject("step_id", UUID.class), rows.getObject("saga_id", UUID.class),
                            rows.getString("saga_type"), rows.getString("service"), rows.getString("step"),
                            rows.getBoolean("compensation"), rows.getBoolean("rejected"), rows.getString("reason"),
                            rows.getString("player_id"), rows.wasNull() ? null : amount,
                            rows.getObject("occurred_at", OffsetDateTime.class).toInstant()));
                }
                return steps;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not read the steps of saga " + sagaId, e);
        }
    }
}
