package io.github.caidue.deuce.weather.adapter.out.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.weather.adapter.out.messaging.contract.RainStartedV1;
import io.github.caidue.deuce.weather.application.command.port.WeatherEventPublisher;
import io.github.caidue.deuce.weather.domain.RainSpell.RainStarted;
import io.debezium.outbox.quarkus.ExportedEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;

/** Maps weather events to contracts/events/weather and writes them to the outbox (ADR 0009). */
@ApplicationScoped
class OutboxWeatherEventPublisher implements WeatherEventPublisher {

    private final Event<ExportedEvent<?, ?>> outbox;
    private final ObjectMapper json;

    OutboxWeatherEventPublisher(Event<ExportedEvent<?, ?>> outbox, ObjectMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    public void publish(RainStarted event) {
        outbox.fire(toOutboxEvent(event));
    }

    WeatherOutboxEvent toOutboxEvent(RainStarted event) {
        return new WeatherOutboxEvent(event.rainId().toString(), "RainStarted.v1", event.occurredAt(),
                json.valueToTree(new RainStartedV1().withRainId(event.rainId()).withStartsAt(event.startsAt())
                        .withEndsAt(event.endsAt()).withOccurredAt(event.occurredAt())));
    }
}
