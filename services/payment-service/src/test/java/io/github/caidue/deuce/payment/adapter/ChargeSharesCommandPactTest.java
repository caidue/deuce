package io.github.caidue.deuce.payment.adapter;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import io.github.caidue.deuce.payment.adapter.in.messaging.ChargeSharesCommandConsumer;
import io.github.caidue.deuce.payment.adapter.in.messaging.RefundBookingCommandConsumer;

/**
 * Consumer-driven message contract (ADR 0008): what payment-service reads from saga-orchestrator's ChargeShares
 * command (ADR 0012), fed through the real Kafka consumer. Writes contracts/pacts/payment-service-saga-orchestrator-commands.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "saga-orchestrator-commands", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class ChargeSharesCommandPactTest {

    private static final String BOOKING = "f4d4e5f6-0000-4000-8000-000000000002";
    private static final String REFUNDED = "f4d4e5f6-0000-4000-8000-000000000012";

    @Inject
    ChargeSharesCommandConsumer consumer;

    @Inject
    RefundBookingCommandConsumer refund;

    @Pact(consumer = "payment-service")
    MessagePact chargeShares(MessagePactBuilder builder) {
        PactDslJsonBody body = new PactDslJsonBody().uuid("bookingId", BOOKING).stringValue("sagaType", "parallel")
                .stringMatcher("occurredAt", "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z", "2026-11-26T10:00:00.123Z");
        // Any number of shares, each with a player and an amount: the consumer charges what it gets.
        body.minArrayLike("shares", 1).stringType("playerId", "pact-ana").integerType("amountCents", 600L)
                .closeObject().closeArray();
        return builder.expectsToReceive("a ChargeShares command")
                .withMetadata(Map.of("eventType", "ChargeShares.v1"))
                .withContent(body)
                .toPact();
    }

    @Pact(consumer = "payment-service")
    MessagePact refundBooking(MessagePactBuilder builder) {
        return builder.expectsToReceive("a RefundBooking command")
                .withMetadata(Map.of("eventType", "RefundBooking.v1"))
                .withContent(new PactDslJsonBody().uuid("bookingId", REFUNDED))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "refundBooking")
    void refundsEveryShare(List<Message> messages) throws Exception {
        ChargesApiTest.charge(UUID.fromString(REFUNDED), "pact-ana", REFUNDED + ":pact-ana").statusCode(200);

        refund.on(record("payment.commands", messages.getFirst()));

        given().queryParam("bookingId", REFUNDED).get("/charges").then().body("status", contains("REFUNDED"));
    }

    @Test
    @PactTestFor(pactMethod = "chargeShares")
    void chargesEveryShare(List<Message> messages) throws Exception {
        consumer.on(record("payment.commands", messages.getFirst()));

        given().queryParam("bookingId", BOOKING).get("/charges").then().body("status", contains("CAPTURED"));
    }

    private static ConsumerRecord<String, String> record(String topic, Message message) {
        RecordHeaders headers = new RecordHeaders(List.of(
                new RecordHeader("id", UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8)),
                new RecordHeader("eventType", ((String) message.getMetadata().get("eventType"))
                        .getBytes(StandardCharsets.UTF_8))));
        return new ConsumerRecord<>(topic, 0, 0, 0L, TimestampType.CREATE_TIME, 0, 0, null, message.contentsAsString(),
                headers, Optional.empty());
    }
}
