package io.github.caidue.deuce.payment.adapter.out.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import io.debezium.outbox.quarkus.ExportedEvent;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** One outbox row; Debezium relays it to {@code payment.events} (key = booking id). */
record PaymentOutboxEvent(String bookingId, String eventType, Instant occurredAt, JsonNode payload, String traceparent)
        implements ExportedEvent<String, JsonNode> {

    @Override
    public String getAggregateId() {
        return bookingId;
    }

    @Override
    public String getAggregateType() {
        return "payment";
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

    @Override
    public Map<String, Object> getAdditionalFieldValues() {
        Map<String, Object> fields = new HashMap<>();
        fields.put("traceparent", traceparent);
        return fields;
    }
}
