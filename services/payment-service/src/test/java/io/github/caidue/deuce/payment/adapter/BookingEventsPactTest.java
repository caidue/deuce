package io.github.caidue.deuce.payment.adapter;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.equalTo;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import io.github.caidue.deuce.payment.adapter.in.messaging.DoublesBookingCancelledConsumer;
import io.github.caidue.deuce.payment.adapter.in.messaging.DoublesBookingFailedConsumer;
import io.github.caidue.deuce.payment.adapter.in.messaging.DoublesBookingRequestedConsumer;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.apache.kafka.common.record.TimestampType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven message contracts (ADR 0008): what payment-service reads from booking-service's events (the
 * Anthology choreography, ADR 0010, and the rain cancellation, ADR 0013), fed through the real Kafka consumers.
 * Writes contracts/pacts/payment-service-booking-service-events.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "booking-service-events", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class BookingEventsPactTest {

    private static final String REQUESTED = "b2c3d4e5-0000-4000-8000-000000000001";
    private static final String FAILED = "b2c3d4e5-0000-4000-8000-000000000002";
    private static final String CANCELLED = "b2c3d4e5-0000-4000-8000-000000000003";

    @Inject
    DoublesBookingRequestedConsumer requested;

    @Inject
    DoublesBookingFailedConsumer failed;

    @Inject
    DoublesBookingCancelledConsumer cancelled;

    @Inject
    DataSource dataSource;

    @Pact(consumer = "payment-service")
    MessagePact doublesBookingRequested(MessagePactBuilder builder) {
        PactDslJsonBody body = new PactDslJsonBody().uuid("bookingId", REQUESTED).stringValue("sagaType", "anthology");
        body.minArrayLike("participants", 1).stringType("playerId", "ana").integerType("shareCents", 600L)
                .closeObject().closeArray();
        return builder.expectsToReceive("a DoublesBookingRequested event of the Anthology saga")
                .withMetadata(Map.of("eventType", "DoublesBookingRequested.v1"))
                .withContent(body)
                .toPact();
    }

    @Pact(consumer = "payment-service")
    MessagePact doublesBookingFailed(MessagePactBuilder builder) {
        return builder.expectsToReceive("a DoublesBookingFailed event of the Anthology saga")
                .withMetadata(Map.of("eventType", "DoublesBookingFailed.v1"))
                .withContent(new PactDslJsonBody().uuid("bookingId", FAILED).stringValue("sagaType", "anthology"))
                .toPact();
    }

    @Pact(consumer = "payment-service")
    MessagePact doublesBookingCancelled(MessagePactBuilder builder) {
        return builder.expectsToReceive("a DoublesBookingCancelled event after rain")
                .withMetadata(Map.of("eventType", "DoublesBookingCancelled.v1"))
                .withContent(new PactDslJsonBody().uuid("bookingId", CANCELLED))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "doublesBookingRequested")
    void recordsTheSharesToCharge(List<Message> messages) throws Exception {
        requested.on(record(messages.getFirst()));

        assertThat(intentExists(REQUESTED)).isTrue();
    }

    @Test
    @PactTestFor(pactMethod = "doublesBookingFailed")
    void refundsAFailedBooking(List<Message> messages) throws Exception {
        ChargesApiTest.charge(UUID.fromString(FAILED), "ana", FAILED + ":ana").statusCode(200);

        failed.on(record(messages.getFirst()));

        given().queryParam("bookingId", FAILED).get("/charges").then().body("status", everyItem(equalTo("REFUNDED")));
    }

    @Test
    @PactTestFor(pactMethod = "doublesBookingCancelled")
    void refundsACancelledBooking(List<Message> messages) throws Exception {
        ChargesApiTest.charge(UUID.fromString(CANCELLED), "ana", CANCELLED + ":ana").statusCode(200);

        cancelled.on(record(messages.getFirst()));

        given().queryParam("bookingId", CANCELLED).get("/charges").then().body("status", everyItem(equalTo("REFUNDED")));
    }

    private boolean intentExists(String bookingId) throws Exception {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT 1 FROM payment_intent WHERE booking_id = ?")) {
            statement.setObject(1, UUID.fromString(bookingId));
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    static ConsumerRecord<String, String> record(Message message) {
        RecordHeaders headers = new RecordHeaders(List.of(
                new RecordHeader("id", UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8)),
                new RecordHeader("eventType", ((String) message.getMetadata().get("eventType"))
                        .getBytes(StandardCharsets.UTF_8))));
        return new ConsumerRecord<>("booking.events", 0, 0, 0L, TimestampType.CREATE_TIME, 0, 0, null,
                message.contentsAsString(), headers, Optional.empty());
    }
}
