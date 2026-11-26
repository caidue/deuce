package io.github.caidue.deuce.weather.adapter.out.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import io.debezium.outbox.quarkus.ExportedEvent;
import java.time.Instant;

/** One outbox row; Debezium relays it to {@code weather.events} (key = rain id). */
record WeatherOutboxEvent(String rainId, String eventType, Instant occurredAt, JsonNode payload)
        implements ExportedEvent<String, JsonNode> {

    @Override
    public String getAggregateId() {
        return rainId;
    }

    @Override
    public String getAggregateType() {
        return "weather";
    }

    @Override
    public String getType() {
        return eventType;
    }

    @Override
    public Instant getTimestamp() {
        return occurredAt;
    }

    @Override
    public JsonNode getPayload() {
        return payload;
    }
}
