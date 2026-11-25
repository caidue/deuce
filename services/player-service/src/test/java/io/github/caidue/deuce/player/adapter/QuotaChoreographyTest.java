package io.github.caidue.deuce.player.adapter;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.smallrye.reactive.messaging.kafka.companion.KafkaCompanion;
import jakarta.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.awaitility.Awaitility;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Anthology saga: player-service reacts to booking events and answers with quota events in its outbox. */
@QuarkusTest
@TestProfile(QuotaChoreographyTest.KeepOutboxRows.class)
class QuotaChoreographyTest {

    public static class KeepOutboxRows implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("quarkus.debezium-outbox.remove-after-insert", "false");
        }
    }

    @Inject
    DataSource dataSource;

    KafkaCompanion kafka;

    @BeforeEach
    void connect() {
        kafka = new KafkaCompanion(ConfigProvider.getConfig().getValue("kafka.bootstrap.servers", String.class));
    }

    @AfterEach
    void close() {
        kafka.close();
    }

    @Test
    void reservesOnceAndAnswersWithQuotaReserved() throws Exception {
        List<String> players = TestPlayers.members(4);
        UUID booking = UUID.randomUUID();
        String eventId = UUID.randomUUID().toString();

        send(eventId, "DoublesBookingRequested.v1", requested(booking, players, "anthology"));
        send(eventId, "DoublesBookingRequested.v1", requested(booking, players, "anthology"));   // redelivery

        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                given().get("/quota-reservations/" + booking).then().statusCode(200));
        assertThat(outboxTypes(booking)).containsExactly("QuotaReserved.v1");
    }

    @Test
    void answersWithQuotaRejected() {
        List<String> players = new ArrayList<>(TestPlayers.members(3));
        players.add(TestPlayers.register("NONE"));
        UUID booking = UUID.randomUUID();

        send(UUID.randomUUID().toString(), "DoublesBookingRequested.v1", requested(booking, players, "anthology"));

        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> outboxTypes(booking).contains("QuotaRejected.v1"));
        given().get("/quota-reservations/" + booking).then().statusCode(404);
    }

    @Test
    void releasesWhenTheBookingFails() {
        List<String> players = TestPlayers.members(4);
        UUID booking = UUID.randomUUID();
        send(UUID.randomUUID().toString(), "DoublesBookingRequested.v1", requested(booking, players, "anthology"));
        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                given().get("/quota-reservations/" + booking).then().statusCode(200));

        send(UUID.randomUUID().toString(), "DoublesBookingFailed.v1", """
                {"bookingId":"%s","sagaType":"anthology","reason":"PAYMENT_DECLINED","playerIds":%s,
                 "occurredAt":"2026-11-25T10:00:01Z"}""".formatted(booking, json(players)));

        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                given().get("/quota-reservations/" + booking).then().statusCode(404));
    }

    @Test
    void ignoresOtherSagaVariants() throws Exception {
        UUID booking = UUID.randomUUID();
        send(UUID.randomUUID().toString(), "DoublesBookingRequested.v1", requested(booking, TestPlayers.members(4), "epic"));
        UUID marker = UUID.randomUUID();
        send(UUID.randomUUID().toString(), "DoublesBookingRequested.v1", requested(marker, TestPlayers.members(4), "anthology"));

        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> !outboxTypes(marker).isEmpty());
        assertThat(outboxTypes(booking)).isEmpty();
    }

    private void send(String eventId, String type, String value) {
        kafka.produceStrings().fromRecords(new ProducerRecord<>("booking.events", null, UUID.randomUUID().toString(), value,
                List.of(new RecordHeader("id", eventId.getBytes(StandardCharsets.UTF_8)),
                        new RecordHeader("eventType", type.getBytes(StandardCharsets.UTF_8)))))
                .awaitCompletion();
    }

    private static String requested(UUID booking, List<String> players, String sagaType) {
        String participants = players.stream().map(p -> "{\"playerId\":\"%s\",\"shareCents\":600}".formatted(p))
                .collect(Collectors.joining(","));
        return """
                {"bookingId":"%s","sagaType":"%s","courtId":"clay-1","startsAt":"2026-12-24T09:00:00Z",
                 "endsAt":"2026-12-24T10:00:00Z","holdExpiresAt":"2026-11-25T10:05:00Z","priceCents":2400,
                 "participants":[%s],"occurredAt":"2026-11-25T10:00:00Z"}""".formatted(booking, sagaType, participants);
    }

    private static String json(List<String> values) {
        return values.stream().map(v -> "\"" + v + "\"").collect(Collectors.joining(",", "[", "]"));
    }

    private List<String> outboxTypes(UUID booking) throws Exception {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT type FROM outbox_event WHERE aggregateid = ? ORDER BY timestamp")) {
            statement.setString(1, booking.toString());
            List<String> types = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    types.add(rows.getString(1));
                }
            }
            return types;
        }
    }
}
