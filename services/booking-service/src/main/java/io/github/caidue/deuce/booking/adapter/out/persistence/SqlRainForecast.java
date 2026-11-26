package io.github.caidue.deuce.booking.adapter.out.persistence;

import io.github.caidue.deuce.booking.application.command.port.RainForecast;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import java.time.Instant;

/** Rain windows in booking-service's own database (a local copy of weather-service's RainStarted). */
@ApplicationScoped
class SqlRainForecast implements RainForecast {

    private final EntityManager entityManager;

    SqlRainForecast(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public void add(Instant from, Instant until) {
        entityManager.createNativeQuery("INSERT INTO rain_window (starts_at, ends_at) VALUES (?1, ?2)")
                .setParameter(1, from).setParameter(2, until).executeUpdate();
    }

    @Override
    public boolean rainsAt(Instant startsAt) {
        return ((Number) entityManager.createNativeQuery(
                        "SELECT count(*) FROM rain_window WHERE starts_at <= ?1 AND ?1 < ends_at")
                .setParameter(1, startsAt).getSingleResult()).longValue() > 0;
    }
}
