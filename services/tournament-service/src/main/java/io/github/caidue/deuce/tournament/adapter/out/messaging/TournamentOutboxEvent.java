package io.github.caidue.deuce.tournament.adapter.out.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import io.debezium.outbox.quarkus.ExportedEvent;
import java.time.Instant;

/** One outbox row; Debezium relays it to {@code tournament.events} (key = tournament id). */
record TournamentOutboxEvent(String tournamentId, String eventType, Instant occurredAt, JsonNode payload)
        implements ExportedEvent<String, JsonNode> {

    @Override
    public String getAggregateId() {
        return tournamentId;
    }

    @Override
    public String getAggregateType() {
        return "tournament";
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
