package io.github.caidue.deuce.booking.adapter.out.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import io.debezium.outbox.quarkus.ExportedEvent;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * One row in the outbox table. Debezium's outbox event router turns it into a Kafka record:
 * topic {@code booking.events}, key = booking id, headers {@code id}, {@code eventType} and
 * {@code traceparent} (W3C trace context, so the consumer's span joins the request's trace).
 */
record BookingOutboxEvent(String bookingId, String eventType, Instant occurredAt, JsonNode payload, String traceparent)
        implements ExportedEvent<String, JsonNode> {

    static final String AGGREGATE_TYPE = "booking";

    @Override
    public String getAggregateId() {
        return bookingId;
    }

    @Override
    public String getAggregateType() {
        return AGGREGATE_TYPE;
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
        fields.put("traceparent", traceparent);   // null outside a trace
        return fields;
    }
}
