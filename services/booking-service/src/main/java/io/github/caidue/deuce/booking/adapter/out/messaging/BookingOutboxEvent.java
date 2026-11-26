package io.github.caidue.deuce.booking.adapter.out.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import io.debezium.outbox.quarkus.ExportedEvent;
import java.time.Instant;

/**
 * One row in the outbox table. Debezium's outbox event router turns it into a Kafka record:
 * topic {@code booking.events}, key = booking id, headers {@code id} and {@code eventType}. With tracing on, the
 * extension also fills {@code tracingspancontext}; Debezium continues the trace from it and adds the
 * {@code traceparent} header (ADR 0009).
 */
record BookingOutboxEvent(String bookingId, String eventType, Instant occurredAt, JsonNode payload)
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
}
