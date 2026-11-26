package io.github.caidue.deuce.weather.application.command.port;

import io.github.caidue.deuce.weather.domain.RainSpell.RainStarted;

/** Publishes weather events in the current transaction (transactional outbox, ADR 0009). */
public interface WeatherEventPublisher {

    void publish(RainStarted event);
}
