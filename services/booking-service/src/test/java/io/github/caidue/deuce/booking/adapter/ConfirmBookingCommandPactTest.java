package io.github.caidue.deuce.booking.adapter;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonArray;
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
import io.github.caidue.deuce.booking.adapter.in.messaging.ConfirmBookingCommandConsumer;
import io.github.caidue.deuce.booking.adapter.in.messaging.FailBookingCommandConsumer;
import io.restassured.http.ContentType;

/**
 * Consumer-driven message contract (ADR 0008): what booking-service reads from saga-orchestrator's ConfirmBooking
 * command (ADR 0012), fed through the real Kafka consumer. Writes contracts/pacts/booking-service-saga-orchestrator-commands.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "saga-orchestrator-commands", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class ConfirmBookingCommandPactTest {

    private static final String BOOKING = "f4d4e5f6-0000-4000-8000-000000000003";
    private static final String FAILED = "f4d4e5f6-0000-4000-8000-000000000013";

    @Inject
    ConfirmBookingCommandConsumer consumer;

    @Inject
    FailBookingCommandConsumer fail;

    @Pact(consumer = "booking-service")
    MessagePact confirmBooking(MessagePactBuilder builder) {
        return builder.expectsToReceive("a ConfirmBooking command")
                .withMetadata(Map.of("eventType", "ConfirmBooking.v1"))
                .withContent(new PactDslJsonBody().uuid("bookingId", BOOKING).stringValue("sagaType", "fantasy-fiction")
                        .stringMatcher("occurredAt", "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z", "2026-11-26T10:00:00.123Z"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "confirmBooking")
    void confirmsTheHeldBooking(List<Message> messages) throws Exception {
        given().contentType(ContentType.JSON)
                .body(Map.of("bookingId", BOOKING, "sagaType", "fantasy-fiction", "courtId", "indoor-1",
                        "startsAt", "2030-06-07T08:00:00Z", "playerIds", List.of("ana", "ben", "carla", "dan")))
                .post("/internal/doubles-bookings").then().statusCode(200);

        consumer.on(record("booking.commands", messages.getFirst()));

        given().get("/doubles-bookings/" + BOOKING).then().body("status", equalTo("CONFIRMED"));
    }

    @Pact(consumer = "booking-service")
    MessagePact failBooking(MessagePactBuilder builder) {
        return builder.expectsToReceive("a FailBooking command")
                .withMetadata(Map.of("eventType", "FailBooking.v1"))
                .withContent(new PactDslJsonBody().uuid("bookingId", FAILED).stringType("reason", "PAYMENT_DECLINED"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "failBooking")
    void failsTheHeldBooking(List<Message> messages) throws Exception {
        PactRecords.hold(FAILED, "fantasy-fiction", "indoor-1", "2030-06-07T09:00:00Z");

        fail.on(record("booking.commands", messages.getFirst()));

        given().get("/doubles-bookings/" + FAILED).then().body("status", equalTo("FAILED"))
                .body("failureReason", equalTo("PAYMENT_DECLINED"));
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
