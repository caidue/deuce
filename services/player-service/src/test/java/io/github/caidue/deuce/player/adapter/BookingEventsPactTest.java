package io.github.caidue.deuce.player.adapter;

import static io.restassured.RestAssured.given;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import io.github.caidue.deuce.player.adapter.in.messaging.DoublesBookingCancelledConsumer;
import io.github.caidue.deuce.player.adapter.in.messaging.DoublesBookingFailedConsumer;
import io.github.caidue.deuce.player.adapter.in.messaging.DoublesBookingRequestedConsumer;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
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
 * Consumer-driven message contracts (ADR 0008): what player-service reads from booking-service's events (the
 * Anthology choreography, ADR 0010, and the rain cancellation, ADR 0013), fed through the real Kafka consumers.
 * Writes contracts/pacts/player-service-booking-service-events.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "booking-service-events", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class BookingEventsPactTest {

    private static final String INSTANT = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";
    private static final String REQUESTED = "a1b2c3d4-0000-4000-8000-000000000001";
    private static final String FAILED = "a1b2c3d4-0000-4000-8000-000000000002";
    private static final String CANCELLED = "a1b2c3d4-0000-4000-8000-000000000003";
    private static final List<String> PLAYERS = List.of("pact-ev-ana", "pact-ev-ben", "pact-ev-carla", "pact-ev-dan");

    @Inject
    DoublesBookingRequestedConsumer requested;

    @Inject
    DoublesBookingFailedConsumer failed;

    @Inject
    DoublesBookingCancelledConsumer cancelled;

    @BeforeEach
    void members() {
        PLAYERS.forEach(id -> given().contentType(ContentType.JSON).body(Map.of("name", id, "membership", "MEMBER"))
                .put("/players/" + id).then().statusCode(204));
    }

    @Pact(consumer = "player-service")
    MessagePact doublesBookingRequested(MessagePactBuilder builder) {
        PactDslJsonBody body = new PactDslJsonBody().uuid("bookingId", REQUESTED).stringValue("sagaType", "anthology")
                .stringMatcher("endsAt", INSTANT, "2030-06-02T09:00:00Z");
        body.minArrayLike("participants", 1).stringType("playerId", PLAYERS.getFirst()).closeObject().closeArray();
        return builder.expectsToReceive("a DoublesBookingRequested event of the Anthology saga")
                .withMetadata(Map.of("eventType", "DoublesBookingRequested.v1"))
                .withContent(body)
                .toPact();
    }

    @Pact(consumer = "player-service")
    MessagePact doublesBookingFailed(MessagePactBuilder builder) {
        return builder.expectsToReceive("a DoublesBookingFailed event of the Anthology saga")
                .withMetadata(Map.of("eventType", "DoublesBookingFailed.v1"))
                .withContent(new PactDslJsonBody().uuid("bookingId", FAILED).stringValue("sagaType", "anthology"))
                .toPact();
    }

    @Pact(consumer = "player-service")
    MessagePact doublesBookingCancelled(MessagePactBuilder builder) {
        return builder.expectsToReceive("a DoublesBookingCancelled event after rain")
                .withMetadata(Map.of("eventType", "DoublesBookingCancelled.v1"))
                .withContent(new PactDslJsonBody().uuid("bookingId", CANCELLED))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "doublesBookingRequested")
    void reservesTheQuota(List<Message> messages) throws Exception {
        // The pact's example names one participant; the players of this test stand in for all four.
        String content = messages.getFirst().contentsAsString().replace(PLAYERS.getFirst(), PLAYERS.get(1));
        requested.on(record(content, "DoublesBookingRequested.v1"));

        given().get("/quota-reservations/" + REQUESTED).then().statusCode(200);
    }

    @Test
    @PactTestFor(pactMethod = "doublesBookingFailed")
    void releasesTheQuotaOfAFailedBooking(List<Message> messages) throws Exception {
        reserve(FAILED);

        failed.on(record(messages.getFirst().contentsAsString(), "DoublesBookingFailed.v1"));

        given().get("/quota-reservations/" + FAILED).then().statusCode(404);
    }

    @Test
    @PactTestFor(pactMethod = "doublesBookingCancelled")
    void releasesTheQuotaOfACancelledBooking(List<Message> messages) throws Exception {
        reserve(CANCELLED);

        cancelled.on(record(messages.getFirst().contentsAsString(), "DoublesBookingCancelled.v1"));

        given().get("/quota-reservations/" + CANCELLED).then().statusCode(404);
    }

    /** A reservation to release, made the way the Anthology saga makes it. */
    private void reserve(String bookingId) throws Exception {
        String participants = String.join(",", PLAYERS.stream().map(p -> "{\"playerId\":\"%s\",\"shareCents\":600}"
                .formatted(p)).toList());
        requested.on(record("""
                {"bookingId":"%s","sagaType":"anthology","courtId":"clay-1","startsAt":"2030-06-02T08:00:00Z",
                 "endsAt":"2030-06-02T09:00:00Z","holdExpiresAt":"2030-06-01T10:05:00Z","priceCents":2400,
                 "participants":[%s],"occurredAt":"2030-06-01T10:00:00Z"}""".formatted(bookingId, participants),
                "DoublesBookingRequested.v1"));
        given().get("/quota-reservations/" + bookingId).then().statusCode(200);
    }

    private static ConsumerRecord<String, String> record(String content, String eventType) {
        RecordHeaders headers = new RecordHeaders(List.of(
                new RecordHeader("id", UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8)),
                new RecordHeader("eventType", eventType.getBytes(StandardCharsets.UTF_8))));
        return new ConsumerRecord<>("booking.events", 0, 0, 0L, TimestampType.CREATE_TIME, 0, 0, null, content, headers,
                Optional.empty());
    }
}
