package io.github.caidue.deuce.coaching.adapter.out.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import io.debezium.outbox.quarkus.ExportedEvent;
import java.time.Instant;

/** One outbox row; Debezium relays it to {@code coaching.events} (key = lesson id). */
record CoachingOutboxEvent(String lessonId, String eventType, Instant occurredAt, JsonNode payload)
        implements ExportedEvent<String, JsonNode> {

    @Override
    public String getAggregateId() {
        return lessonId;
    }

    @Override
    public String getAggregateType() {
        return "coaching";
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
