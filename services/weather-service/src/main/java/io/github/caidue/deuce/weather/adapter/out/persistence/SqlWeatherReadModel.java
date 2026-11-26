package io.github.caidue.deuce.weather.adapter.out.persistence;

import io.github.caidue.deuce.weather.application.query.port.WeatherReadModel;
import io.github.caidue.deuce.weather.application.query.view.RainView;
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

/** Read side: plain SQL into views (ADR 0007). */
@ApplicationScoped
class SqlWeatherReadModel implements WeatherReadModel {

    private final DataSource dataSource;

    SqlWeatherReadModel(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<RainView> rain() {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT id, starts_at, ends_at FROM rain_spell ORDER BY created_at DESC LIMIT 50");
                ResultSet rows = select.executeQuery()) {
            List<RainView> rain = new ArrayList<>();
            while (rows.next()) {
                rain.add(new RainView(rows.getObject("id", UUID.class),
                        rows.getObject("starts_at", OffsetDateTime.class).toInstant(),
                        rows.getObject("ends_at", OffsetDateTime.class).toInstant()));
            }
            return rain;
        } catch (SQLException e) {
            throw new IllegalStateException("Read model query failed", e);
        }
    }
}
