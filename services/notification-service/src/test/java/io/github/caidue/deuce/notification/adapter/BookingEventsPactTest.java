package io.github.caidue.deuce.notification.adapter;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.hasItem;

import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslJsonRootValue;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import au.com.dius.pact.consumer.MessagePactBuilder;
import io.github.caidue.deuce.notification.adapter.in.messaging.BookingCancelledConsumer;
import io.github.caidue.deuce.notification.adapter.in.messaging.BookingEventsConsumer;
import io.github.caidue.deuce.notification.adapter.in.messaging.DoublesBookingCancelledConsumer;
import io.github.caidue.deuce.notification.adapter.in.messaging.MovedIndoorsConsumer;
import io.github.caidue.deuce.notification.adapter.in.messaging.RainedOutConsumer;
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

/**
 * Consumer-driven message contracts (ADR 0008): what notification-service reads from booking-service's events, fed
 * through the real Kafka consumers. Writes contracts/pacts/notification-service-booking-service-events.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "booking-service-events", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class BookingEventsPactTest {

    static final String INSTANT = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";
    private static final String BOOKING = "0d1e2f3a-4b5c-4d6e-8f70-8192a3b4c5d6";

    @Inject
    BookingEventsConsumer held;

    @Inject
    RainedOutConsumer rainedOut;

    @Inject
    MovedIndoorsConsumer movedIndoors;

    @Inject
    DoublesBookingCancelledConsumer doublesCancelled;

    @Inject
    BookingCancelledConsumer cancelled;

    private static PactDslJsonBody booking() {
        return new PactDslJsonBody().uuid("bookingId", BOOKING).stringType("courtId", "clay-1")
                .stringMatcher("startsAt", INSTANT, "2030-06-02T08:00:00Z");
    }

    private static PactDslJsonBody withPlayers(PactDslJsonBody body, String example) {
        body.minArrayLike("playerIds", 1, PactDslJsonRootValue.stringType(example), 4);
        return body;
    }

    @Pact(consumer = "notification-service")
    MessagePact bookingHeld(MessagePactBuilder builder) {
        return builder.expectsToReceive("a BookingHeld event").withMetadata(Map.of("eventType", "BookingHeld.v1"))
                .withContent(booking().stringType("playerId", "pact-held")
                        .stringMatcher("holdExpiresAt", INSTANT, "2030-06-01T10:05:00Z"))
                .toPact();
    }

    @Pact(consumer = "notification-service")
    MessagePact bookingRainedOut(MessagePactBuilder builder) {
        return builder.expectsToReceive("a BookingRainedOut event").withMetadata(Map.of("eventType", "BookingRainedOut.v1"))
                .withContent(withPlayers(booking(), "pact-rained-out"))
                .toPact();
    }

    @Pact(consumer = "notification-service")
    MessagePact bookingMovedIndoors(MessagePactBuilder builder) {
        return builder.expectsToReceive("a BookingMovedIndoors event")
                .withMetadata(Map.of("eventType", "BookingMovedIndoors.v1"))
                .withContent(withPlayers(booking(), "pact-moved").stringType("fromCourtId", "clay-1"))
                .toPact();
    }

    @Pact(consumer = "notification-service")
    MessagePact doublesBookingCancelled(MessagePactBuilder builder) {
        return builder.expectsToReceive("a DoublesBookingCancelled event after rain")
                .withMetadata(Map.of("eventType", "DoublesBookingCancelled.v1"))
                .withContent(withPlayers(booking(), "pact-cancelled-doubles").stringValue("reason", "RAINED_OUT"))
                .toPact();
    }

    @Pact(consumer = "notification-service")
    MessagePact bookingCancelled(MessagePactBuilder builder) {
        return builder.expectsToReceive("a BookingCancelled event").withMetadata(Map.of("eventType", "BookingCancelled.v1"))
                .withContent(booking().stringType("playerId", "pact-cancelled"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "bookingHeld")
    void notifiesAHeldCourt(List<Message> messages) throws Exception {
        held.onBookingEvent(record(messages.getFirst()));
        notified("pact-held", "COURT_HELD");
    }

    @Test
    @PactTestFor(pactMethod = "bookingRainedOut")
    void notifiesARainOut(List<Message> messages) throws Exception {
        rainedOut.onBookingRainedOut(record(messages.getFirst()));
        notified("pact-rained-out", "RAINED_OUT");
    }

    @Test
    @PactTestFor(pactMethod = "bookingMovedIndoors")
    void notifiesAMoveIndoors(List<Message> messages) throws Exception {
        movedIndoors.onBookingMovedIndoors(record(messages.getFirst()));
        notified("pact-moved", "MOVED_INDOORS");
    }

    @Test
    @PactTestFor(pactMethod = "doublesBookingCancelled")
    void notifiesADoublesCancellation(List<Message> messages) throws Exception {
        doublesCancelled.onDoublesBookingCancelled(record(messages.getFirst()));
        notified("pact-cancelled-doubles", "CANCELLED");
    }

    @Test
    @PactTestFor(pactMethod = "bookingCancelled")
    void notifiesACancellation(List<Message> messages) throws Exception {
        cancelled.onBookingCancelled(record(messages.getFirst()));
        notified("pact-cancelled", "CANCELLED");
    }

    private static void notified(String player, String kind) {
        given().queryParam("playerId", player).get("/notifications").then().statusCode(200).body("kind", hasItem(kind));
    }

    static ConsumerRecord<String, String> record(Message message) {
        RecordHeaders headers = new RecordHeaders(List.of(
                new RecordHeader("id", UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8)),
                new RecordHeader("eventType", ((String) message.getMetadata().get("eventType"))
                        .getBytes(StandardCharsets.UTF_8))));
        return new ConsumerRecord<>("booking.events", 0, 0, 0L, TimestampType.CREATE_TIME, 0, 0, BOOKING,
                message.contentsAsString(), headers, Optional.empty());
    }
}
