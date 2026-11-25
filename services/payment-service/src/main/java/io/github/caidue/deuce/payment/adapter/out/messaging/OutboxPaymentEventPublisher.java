package io.github.caidue.deuce.payment.adapter.out.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.debezium.outbox.quarkus.ExportedEvent;
import io.github.caidue.deuce.payment.adapter.out.messaging.contract.Charge;
import io.github.caidue.deuce.payment.adapter.out.messaging.contract.PaymentsCompletedV1;
import io.github.caidue.deuce.payment.adapter.out.messaging.contract.PaymentsFailedV1;
import io.github.caidue.deuce.payment.application.command.port.PaymentEventPublisher;
import io.github.caidue.deuce.payment.domain.PaymentEvent;
import io.github.caidue.deuce.payment.domain.PaymentEvent.PaymentsCompleted;
import io.github.caidue.deuce.payment.domain.PaymentEvent.PaymentsFailed;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Maps payment events to contracts/events/payment and writes them to the outbox (ADR 0009). */
@ApplicationScoped
class OutboxPaymentEventPublisher implements PaymentEventPublisher {

    private final Event<ExportedEvent<?, ?>> outbox;
    private final ObjectMapper json;

    OutboxPaymentEventPublisher(Event<ExportedEvent<?, ?>> outbox, ObjectMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    public void publish(List<PaymentEvent> events) {
        events.forEach(event -> outbox.fire(toOutboxEvent(event)));
    }

    private PaymentOutboxEvent toOutboxEvent(PaymentEvent event) {
        return switch (event) {
            case PaymentsCompleted completed -> outboxEvent(event, "PaymentsCompleted.v1", new PaymentsCompletedV1()
                    .withBookingId(completed.bookingId())
                    .withSagaType(completed.sagaType())
                    .withCharges(completed.charges().stream()
                            .map(c -> new Charge().withChargeId(c.chargeId()).withPlayerId(c.playerId())
                                    .withAmountCents(c.amountCents()))
                            .toList())
                    .withOccurredAt(completed.occurredAt()));
            case PaymentsFailed failed -> outboxEvent(event, "PaymentsFailed.v1", new PaymentsFailedV1()
                    .withBookingId(failed.bookingId())
                    .withSagaType(failed.sagaType())
                    .withPlayerId(failed.declinedPlayerId())
                    .withReason("PAYMENT_DECLINED")
                    .withOccurredAt(failed.occurredAt()));
        };
    }

    private PaymentOutboxEvent outboxEvent(PaymentEvent event, String type, Object payload) {
        Map<String, String> trace = new HashMap<>();
        W3CTraceContextPropagator.getInstance().inject(Context.current(), trace, Map::put);
        return new PaymentOutboxEvent(event.bookingId().toString(), type, event.occurredAt(), json.valueToTree(payload),
                trace.get("traceparent"));
    }
}
