package io.github.caidue.deuce.notification.adapter;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.reactive.messaging.kafka.companion.KafkaCompanion;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.awaitility.Awaitility;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Messages shaped like the ones Debezium's outbox router writes: headers id and eventType, JSON value. */
@QuarkusTest
class BookingEventsConsumerTest {

    @ConfigProperty(name = "kafka.bootstrap.servers")
    String bootstrapServers;

    KafkaCompanion kafka;

    @BeforeEach
    void connect() {
        kafka = new KafkaCompanion(bootstrapServers);
    }

    @AfterEach
    void close() {
        kafka.close();
    }

    @Test
    void notifiesThePlayerOnceEvenIfTheEventArrivesTwice() {
        String player = "player-" + UUID.randomUUID();
        String eventId = UUID.randomUUID().toString();
        String event = bookingHeld(player, "");

        send(eventId, "BookingHeld.v1", event);
        send(eventId, "BookingHeld.v1", event);    // redelivery, e.g. after a consumer restart
        awaitProcessed();

        given().queryParam("playerId", player).get("/notifications").then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].kind", equalTo("COURT_HELD"))
                .body("[0].text", containsString("clay-1 is held for you on Sat 28 Nov 10:00. Confirm by 20:05"));
    }

    @Test
    void ignoresEventTypesItDoesNotHandle() {
        String player = "player-" + UUID.randomUUID();

        send(UUID.randomUUID().toString(), "BookingConfirmed.v1", bookingHeld(player, ""));
        awaitProcessed();

        given().queryParam("playerId", player).get("/notifications").then().body("$", hasSize(0));
    }

    @Test
    void ignoresUnknownFields() {
        String player = "player-" + UUID.randomUUID();

        send(UUID.randomUUID().toString(), "BookingHeld.v1", bookingHeld(player, ",\"addedInALaterVersion\":42"));

        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                given().queryParam("playerId", player).get("/notifications").then().body("$", hasSize(1)));
    }

    @Test
    void tellsEveryPlayerWhatTheRainDidToTheirBooking() {
        String first = "player-" + UUID.randomUUID();
        String second = "player-" + UUID.randomUUID();
        String booking = UUID.randomUUID().toString();
        String players = "[\"%s\",\"%s\"]".formatted(first, second);
        String rainedOut = """
                {"bookingId":"%s","courtId":"clay-1","startsAt":"2026-11-28T09:00:00Z","playerIds":%s,
                 "occurredAt":"2026-11-28T08:00:00Z"}
                """.formatted(booking, players);
        String movedIndoors = """
                {"bookingId":"%s","courtId":"indoor-1","fromCourtId":"clay-1","startsAt":"2026-11-28T09:00:00Z",
                 "playerIds":%s,"occurredAt":"2026-11-28T08:00:02Z"}
                """.formatted(booking, players);
        String rainedOutEvent = UUID.randomUUID().toString();

        send(rainedOutEvent, "BookingRainedOut.v1", rainedOut);
        send(rainedOutEvent, "BookingRainedOut.v1", rainedOut);    // redelivery
        send(UUID.randomUUID().toString(), "BookingMovedIndoors.v1", movedIndoors);
        // Each event type has its own consumer group, so wait for a marker behind the redelivery in its channel.
        String marker = "marker-" + UUID.randomUUID();
        send(UUID.randomUUID().toString(), "BookingRainedOut.v1", rainedOut.replace(players, "[\"" + marker + "\"]"));

        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            given().queryParam("playerId", marker).get("/notifications").then().body("$", hasSize(1));
            for (String player : List.of(first, second)) {
                given().queryParam("playerId", player).get("/notifications").then().statusCode(200)
                        .body("kind", containsInAnyOrder("RAINED_OUT", "MOVED_INDOORS"))
                        .body("text", hasItem(containsString("Rain on clay-1 on Sat 28 Nov 10:00")))
                        .body("text", hasItem(containsString("moved from clay-1 to indoor-1")));
            }
        });
    }

    @Test
    void tellsThePlayersThatARainedOutBookingIsCancelledAndRefunded() {
        String player = "player-" + UUID.randomUUID();

        send(UUID.randomUUID().toString(), "DoublesBookingCancelled.v1", """
                {"bookingId":"%s","courtId":"clay-2","startsAt":"2026-11-28T09:00:00Z","playerIds":["%s"],
                 "reason":"RAINED_OUT","sagaType":"anthology","occurredAt":"2026-11-28T08:10:00Z"}
                """.formatted(UUID.randomUUID(), player));

        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                given().queryParam("playerId", player).get("/notifications").then()
                        .body("$", hasSize(1))
                        .body("[0].kind", equalTo("CANCELLED"))
                        .body("[0].text", containsString("clay-2 on Sat 28 Nov 10:00 is cancelled. No indoor court freed up")));
    }

    /** Sends a marker event behind the others and waits for it: the topic has one partition, so all earlier ones are done. */
    private void awaitProcessed() {
        String marker = "marker-" + UUID.randomUUID();
        send(UUID.randomUUID().toString(), "BookingHeld.v1", bookingHeld(marker, ""));
        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                given().queryParam("playerId", marker).get("/notifications").then().body("$", hasSize(1)));
    }

    private void send(String eventId, String eventType, String value) {
        List<Header> headers = List.of(
                new RecordHeader("id", eventId.getBytes(StandardCharsets.UTF_8)),
                new RecordHeader("eventType", eventType.getBytes(StandardCharsets.UTF_8)));
        kafka.produceStrings()
                .fromRecords(new ProducerRecord<>("booking.events", null, UUID.randomUUID().toString(), value, headers))
                .awaitCompletion();
    }

    private static String bookingHeld(String player, String extraFields) {
        return """
                {"bookingId":"%s","courtId":"clay-1","playerId":"%s",
                 "startsAt":"2026-11-28T09:00:00Z","endsAt":"2026-11-28T10:00:00Z",
                 "holdExpiresAt":"2026-11-25T19:05:00Z","occurredAt":"2026-11-25T19:00:00Z"%s}
                """.formatted(UUID.randomUUID(), player, extraFields);
    }
}
