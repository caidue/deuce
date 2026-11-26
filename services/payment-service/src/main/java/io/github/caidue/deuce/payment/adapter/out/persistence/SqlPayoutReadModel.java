package io.github.caidue.deuce.payment.adapter.out.persistence;

import io.github.caidue.deuce.payment.application.query.port.PayoutReadModel;
import io.github.caidue.deuce.payment.application.query.view.PayoutView;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;

/** Read side: plain SQL into views (ADR 0007). */
@ApplicationScoped
class SqlPayoutReadModel implements PayoutReadModel {

    private final DataSource dataSource;

    SqlPayoutReadModel(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<PayoutView> forReference(UUID reference) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT id, reference, payee, amount_cents, status FROM payout WHERE reference = ? ORDER BY paid_at, payee")) {
            select.setObject(1, reference);
            try (ResultSet rows = select.executeQuery()) {
                List<PayoutView> payouts = new ArrayList<>();
                while (rows.next()) {
                    payouts.add(new PayoutView(rows.getObject("id", UUID.class), rows.getObject("reference", UUID.class),
                            rows.getString("payee"), rows.getLong("amount_cents"), rows.getString("status")));
                }
                return payouts;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }
}
