package io.github.caidue.deuce.orchestrator.adapter.in.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.apache.kafka.common.record.TimestampType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven message contracts (ADR 0008): the participants' events that saga-orchestrator reads as answers to
 * the async orchestrated sagas (ADR 0012), fed through the real Kafka consumer. The forwarded answer is recorded
 * by {@link RecordingSagaSignals} instead of signalling Temporal. Writes contracts/pacts/saga-orchestrator-{player,payment,booking}-service-events.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class ParticipantEventsPactTest {

    private static final String BOOKING = "d4e5f6a7-0000-4000-8000-000000000001";

    @Inject
    ReplyConsumer consumer;

    @Inject
    RecordingSagaSignals signals;

    @BeforeEach
    void recordSignals() {
        signals.clear();
    }

    private static PactDslJsonBody answer(String sagaType) {
        return new PactDslJsonBody().uuid("bookingId", BOOKING).stringValue("sagaType", sagaType);
    }

    @Pact(consumer = "saga-orchestrator", provider = "player-service-events")
    MessagePact quotaReserved(MessagePactBuilder builder) {
        return builder.expectsToReceive("a QuotaReserved event of the Fantasy Fiction saga")
                .withMetadata(Map.of("eventType", "QuotaReserved.v1")).withContent(answer("fantasy-fiction")).toPact();
    }

    @Pact(consumer = "saga-orchestrator", provider = "player-service-events")
    MessagePact quotaRejected(MessagePactBuilder builder) {
        return builder.expectsToReceive("a QuotaRejected event of the Fantasy Fiction saga")
                .withMetadata(Map.of("eventType", "QuotaRejected.v1"))
                .withContent(answer("fantasy-fiction").stringType("reason", "NO_MEMBERSHIP")).toPact();
    }

    @Pact(consumer = "saga-orchestrator", provider = "payment-service-events")
    MessagePact paymentsCompleted(MessagePactBuilder builder) {
        return builder.expectsToReceive("a PaymentsCompleted event of the Parallel saga")
                .withMetadata(Map.of("eventType", "PaymentsCompleted.v1")).withContent(answer("parallel")).toPact();
    }

    @Pact(consumer = "saga-orchestrator", provider = "payment-service-events")
    MessagePact paymentsFailed(MessagePactBuilder builder) {
        return builder.expectsToReceive("a PaymentsFailed event of the Parallel saga")
                .withMetadata(Map.of("eventType", "PaymentsFailed.v1"))
                .withContent(answer("parallel").stringType("reason", "PAYMENT_DECLINED")).toPact();
    }

    @Pact(consumer = "saga-orchestrator", provider = "booking-service-events")
    MessagePact doublesBookingConfirmed(MessagePactBuilder builder) {
        return builder.expectsToReceive("a DoublesBookingConfirmed event of the Fantasy Fiction saga")
                .withMetadata(Map.of("eventType", "DoublesBookingConfirmed.v1")).withContent(answer("fantasy-fiction"))
                .toPact();
    }

    @Pact(consumer = "saga-orchestrator", provider = "booking-service-events")
    MessagePact doublesBookingFailed(MessagePactBuilder builder) {
        return builder.expectsToReceive("a DoublesBookingFailed event of the Fantasy Fiction saga")
                .withMetadata(Map.of("eventType", "DoublesBookingFailed.v1"))
                .withContent(answer("fantasy-fiction").stringType("reason", "HOLD_EXPIRED")).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "quotaReserved", providerName = "player-service-events")
    void forwardsAReservedQuota(List<Message> messages) throws Exception {
        consumer.onPlayerEvent(record(messages.getFirst()));
        assertThat(signals.forwarded()).containsExactly("fantasy-fiction " + BOOKING + " QuotaReserved null");
    }

    @Test
    @PactTestFor(pactMethod = "quotaRejected", providerName = "player-service-events")
    void forwardsARejectedQuota(List<Message> messages) throws Exception {
        consumer.onPlayerEvent(record(messages.getFirst()));
        assertThat(signals.forwarded()).containsExactly("fantasy-fiction " + BOOKING + " QuotaRejected NO_MEMBERSHIP");
    }

    @Test
    @PactTestFor(pactMethod = "paymentsCompleted", providerName = "payment-service-events")
    void forwardsCompletedPayments(List<Message> messages) throws Exception {
        consumer.onPaymentEvent(record(messages.getFirst()));
        assertThat(signals.forwarded()).containsExactly("parallel " + BOOKING + " PaymentsCompleted null");
    }

    @Test
    @PactTestFor(pactMethod = "paymentsFailed", providerName = "payment-service-events")
    void forwardsFailedPayments(List<Message> messages) throws Exception {
        consumer.onPaymentEvent(record(messages.getFirst()));
        assertThat(signals.forwarded()).containsExactly("parallel " + BOOKING + " PaymentsFailed PAYMENT_DECLINED");
    }

    @Test
    @PactTestFor(pactMethod = "doublesBookingConfirmed", providerName = "booking-service-events")
    void forwardsAConfirmation(List<Message> messages) throws Exception {
        consumer.onBookingEvent(record(messages.getFirst()));
        assertThat(signals.forwarded()).containsExactly("fantasy-fiction " + BOOKING + " DoublesBookingConfirmed null");
    }

    @Test
    @PactTestFor(pactMethod = "doublesBookingFailed", providerName = "booking-service-events")
    void forwardsAFailure(List<Message> messages) throws Exception {
        consumer.onBookingEvent(record(messages.getFirst()));
        assertThat(signals.forwarded()).containsExactly("fantasy-fiction " + BOOKING + " DoublesBookingFailed HOLD_EXPIRED");
    }

    private static ConsumerRecord<String, String> record(Message message) {
        RecordHeaders headers = new RecordHeaders(List.of(
                new RecordHeader("id", UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8)),
                new RecordHeader("eventType", ((String) message.getMetadata().get("eventType"))
                        .getBytes(StandardCharsets.UTF_8))));
        return new ConsumerRecord<>("events", 0, 0, 0L, TimestampType.CREATE_TIME, 0, 0, null,
                message.contentsAsString(), headers, Optional.empty());
    }
}
