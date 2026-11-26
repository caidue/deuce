package io.github.caidue.deuce.player.adapter.out.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.debezium.outbox.quarkus.ExportedEvent;
import io.github.caidue.deuce.player.adapter.out.messaging.contract.QuotaRejectedV1;
import io.github.caidue.deuce.player.adapter.out.messaging.contract.QuotaReservedV1;
import io.github.caidue.deuce.player.application.command.port.QuotaEventPublisher;
import io.github.caidue.deuce.player.domain.QuotaEvent;
import io.github.caidue.deuce.player.domain.QuotaEvent.QuotaRejected;
import io.github.caidue.deuce.player.domain.QuotaEvent.QuotaReserved;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import java.util.List;

/** Maps quota events to contracts/events/player and writes them to the outbox (ADR 0009). */
@ApplicationScoped
class OutboxQuotaEventPublisher implements QuotaEventPublisher {

    private final Event<ExportedEvent<?, ?>> outbox;
    private final ObjectMapper json;

    OutboxQuotaEventPublisher(Event<ExportedEvent<?, ?>> outbox, ObjectMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    public void publish(List<QuotaEvent> events) {
        events.forEach(event -> outbox.fire(toOutboxEvent(event)));
    }

    PlayerOutboxEvent toOutboxEvent(QuotaEvent event) {
        return switch (event) {
            case QuotaReserved reserved -> outboxEvent(event, "QuotaReserved.v1", new QuotaReservedV1()
                    .withBookingId(reserved.bookingId())
                    .withSagaType(reserved.sagaType())
                    .withPlayerIds(reserved.playerIds())
                    .withOccurredAt(reserved.occurredAt()));
            case QuotaRejected rejected -> outboxEvent(event, "QuotaRejected.v1", new QuotaRejectedV1()
                    .withBookingId(rejected.bookingId())
                    .withSagaType(rejected.sagaType())
                    .withPlayerId(rejected.rejection().playerId())
                    .withReason(rejected.rejection().reason().name())
                    .withOccurredAt(rejected.occurredAt()));
        };
    }

    private PlayerOutboxEvent outboxEvent(QuotaEvent event, String type, Object payload) {
        return new PlayerOutboxEvent(event.bookingId().toString(), type, event.occurredAt(), json.valueToTree(payload));
    }
}
