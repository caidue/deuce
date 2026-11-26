package io.github.caidue.deuce.payment.adapter.out.persistence;

import io.github.caidue.deuce.payment.application.query.port.ChargeReadModel;
import io.github.caidue.deuce.payment.application.query.view.ChargeView;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;

@ApplicationScoped
class SqlChargeReadModel implements ChargeReadModel {

    private static final String FOR_BOOKING = """
            SELECT id, booking_id, player_id, amount_cents, status, refunded_cents FROM charge WHERE booking_id = ? ORDER BY player_id
            """;

    private final DataSource dataSource;

    SqlChargeReadModel(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<ChargeView> forBooking(UUID bookingId) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(FOR_BOOKING)) {
            statement.setObject(1, bookingId);
            List<ChargeView> charges = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    charges.add(new ChargeView(rows.getObject("id", UUID.class), rows.getObject("booking_id", UUID.class),
                            rows.getString("player_id"), rows.getLong("amount_cents"), rows.getString("status"), rows.getLong("refunded_cents")));
                }
            }
            return charges;
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }
}
