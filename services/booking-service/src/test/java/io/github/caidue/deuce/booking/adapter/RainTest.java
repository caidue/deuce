package io.github.caidue.deuce.booking.adapter;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

import io.github.caidue.deuce.booking.TestSlots;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import io.smallrye.reactive.messaging.kafka.companion.KafkaCompanion;
import jakarta.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.awaitility.Awaitility;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.Test;

/**
 * Rain over the club (ADR 0013): three doubles on outdoor courts at the same time, one indoor court. The booking made
 * first moves indoors; the other two wait, then are cancelled (waitlist wait 8 s here) and announce it.
 */
@QuarkusTest
@TestProfile(RainTest.WithWaitlistWorker.class)
class RainTest {

    /** Keeps outbox rows to look at, and runs the waitlist worker, which is off in the other tests. */
    public static class WithWaitlistWorker implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("quarkus.debezium-outbox.remove-after-insert", "false",
                    "deuce.booking.waitlist-interval", "0.5s", "deuce.booking.waitlist-wait", "PT8S");
        }
    }

    private static final List<String> PLAYERS = List.of("ana", "ben", "carla", "dan");

    @Inject
    DataSource dataSource;

    private static String confirmedDoubles(String court, Instant startsAt) {
        String booking = UUID.randomUUID().toString();
        given().contentType(ContentType.JSON)
                .body(Map.of("bookingId", booking, "sagaType", "epic", "courtId", court, "startsAt", startsAt.toString(),
                        "playerIds", PLAYERS))
                .post("/internal/doubles-bookings").then().statusCode(200);
        given().post("/internal/doubles-bookings/" + booking + "/confirmation").then().statusCode(200);
        return booking;
    }

    @Test
    void movesTheFirstBookingIndoorsAndCancelsTheRest() throws Exception {
        Instant ten = TestSlots.at(TestSlots.freshDay(), 10);
        List<String> outdoor = new ArrayList<>();
        for (String court : List.of("clay-1", "clay-2", "padel-1")) {
            outdoor.add(confirmedDoubles(court, ten));
        }

        try (KafkaCompanion kafka = new KafkaCompanion(
                ConfigProvider.getConfig().getValue("kafka.bootstrap.servers", String.class))) {
            kafka.produceStrings().fromRecords(new ProducerRecord<>("weather.events", null, UUID.randomUUID().toString(),
                    """
                    {"rainId":"%s","startsAt":"%s","endsAt":"%s","occurredAt":"2026-11-27T10:00:00Z"}""".formatted(
                            UUID.randomUUID(), ten.minusSeconds(3600), ten.plusSeconds(3600)),
                    List.of(new RecordHeader("id", UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8)),
                            new RecordHeader("eventType", "RainStarted.v1".getBytes(StandardCharsets.UTF_8)))))
                    .awaitCompletion();
        }

        Awaitility.await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            given().get("/doubles-bookings/" + outdoor.get(0)).then().body("status", equalTo("CONFIRMED"))
                    .body("courtId", equalTo("indoor-1"));
            given().get("/doubles-bookings/" + outdoor.get(1)).then().body("status", equalTo("CANCELLED"));
            given().get("/doubles-bookings/" + outdoor.get(2)).then().body("status", equalTo("CANCELLED"));
        });
        assertThat(outboxTypes(outdoor.get(0))).endsWith("BookingRainedOut.v1", "BookingMovedIndoors.v1");
        assertThat(outboxTypes(outdoor.get(1))).endsWith("BookingRainedOut.v1", "DoublesBookingCancelled.v1");
    }

    @Inject
    io.quarkus.redis.datasource.RedisDataSource redis;

    @Test
    void outdoorCourtsCannotBeHeldWhileItRains() {
        Instant noon = TestSlots.at(TestSlots.freshDay(), 12);
        rain(noon);
        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                given().contentType(ContentType.JSON).header("X-Saga-Type", "anthology")
                        .body(Map.of("courtId", "clay-1", "startsAt", noon.toString(), "playerIds", PLAYERS))
                        .post("/doubles-bookings").then().statusCode(409).body("type", equalTo("RAINING")));
        given().contentType(ContentType.JSON).header("X-Saga-Type", "anthology")
                .body(Map.of("courtId", "indoor-1", "startsAt", noon.toString(), "playerIds", PLAYERS))
                .post("/doubles-bookings").then().statusCode(202);
    }

    @Test
    void aLostWaitlistIsRebuiltFromTheBookings() throws Exception {
        Instant eleven = TestSlots.at(TestSlots.freshDay(), 11);
        String booking = confirmedDoubles("clay-1", eleven);
        rain(eleven);
        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                given().get("/doubles-bookings/" + booking).then().body("courtId", equalTo("indoor-1")));
        String second = confirmedDoubles("clay-2", eleven.plusSeconds(3600));
        given().contentType(ContentType.JSON).body(Map.of("bookingId", UUID.randomUUID().toString(), "sagaType", "epic",
                        "courtId", "indoor-1", "startsAt", eleven.plusSeconds(3600).toString(), "playerIds", PLAYERS))
                .post("/internal/doubles-bookings").then().statusCode(200);   // indoor-1 is held at 12:00
        rain(eleven.plusSeconds(3600));
        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                given().get("/doubles-bookings/" + second).then().body("status", equalTo("RAINED_OUT")));

        redis.key().keys("waitlist:indoor*").forEach(key -> redis.key().del(key));   // Redis lost the waitlist

        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(redis.sortedSet(String.class).zrange("waitlist:indoor:" + eleven.plusSeconds(3600).getEpochSecond(), 0, -1))
                        .containsExactly(second));
    }

    private static void rain(Instant around) {
        try (KafkaCompanion kafka = new KafkaCompanion(
                ConfigProvider.getConfig().getValue("kafka.bootstrap.servers", String.class))) {
            kafka.produceStrings().fromRecords(new ProducerRecord<>("weather.events", null, UUID.randomUUID().toString(),
                    """
                    {"rainId":"%s","startsAt":"%s","endsAt":"%s","occurredAt":"2026-11-27T10:00:00Z"}""".formatted(
                            UUID.randomUUID(), around.minusSeconds(60), around.plusSeconds(60)),
                    List.of(new RecordHeader("id", UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8)),
                            new RecordHeader("eventType", "RainStarted.v1".getBytes(StandardCharsets.UTF_8)))))
                    .awaitCompletion();
        }
    }

    private List<String> outboxTypes(String booking) throws Exception {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT type FROM outbox_event WHERE aggregateid = ? ORDER BY timestamp")) {
            select.setString(1, booking);
            try (ResultSet rows = select.executeQuery()) {
                List<String> types = new ArrayList<>();
                while (rows.next()) {
                    types.add(rows.getString(1));
                }
                return types;
            }
        }
    }
}
