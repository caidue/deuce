package io.github.caidue.deuce.payment.adapter;

import static io.github.caidue.deuce.payment.adapter.ChargesApiTest.faults;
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

/** Anthology saga: payment-service charges once it knows the shares and that quota is reserved, in any order. */
@QuarkusTest
@TestProfile(SplitPaymentChoreographyTest.KeepOutboxRows.class)
class SplitPaymentChoreographyTest {

    public static class KeepOutboxRows implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("quarkus.debezium-outbox.remove-after-insert", "false");
        }
    }

    private static final List<String> PLAYERS = List.of("ana", "ben", "carla", "dan");

    @Inject
    DataSource dataSource;

    KafkaCompanion kafka;

    @BeforeEach
    void connect() {
        kafka = new KafkaCompanion(ConfigProvider.getConfig().getValue("kafka.bootstrap.servers", String.class));
    }

    @AfterEach
    void close() {
        faults(List.of(), 0);
        kafka.close();
    }

    @Test
    void chargesAllSharesOnceTheQuotaIsReserved() throws Exception {
        UUID booking = UUID.randomUUID();
        String requestId = UUID.randomUUID().toString();

        send("booking.events", requestId, "DoublesBookingRequested.v1", requested(booking));
        send("booking.events", requestId, "DoublesBookingRequested.v1", requested(booking));   // redelivery
        send("player.events", UUID.randomUUID().toString(), "QuotaReserved.v1", reserved(booking));

        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> outboxTypes(booking).contains("PaymentsCompleted.v1"));
        assertThat(chargeStatuses(booking)).containsExactly("CAPTURED", "CAPTURED", "CAPTURED", "CAPTURED");
    }

    @Test
    void handlesQuotaReservedBeforeTheRequest() throws Exception {
        UUID booking = UUID.randomUUID();

        send("player.events", UUID.randomUUID().toString(), "QuotaReserved.v1", reserved(booking));
        send("booking.events", UUID.randomUUID().toString(), "DoublesBookingRequested.v1", requested(booking));

        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> outboxTypes(booking).contains("PaymentsCompleted.v1"));
        assertThat(chargeStatuses(booking)).hasSize(4).containsOnly("CAPTURED");
    }

    @Test
    void refundsEarlierSharesWhenOneIsDeclined() throws Exception {
        faults(List.of("carla"), 0);
        UUID booking = UUID.randomUUID();

        send("booking.events", UUID.randomUUID().toString(), "DoublesBookingRequested.v1", requested(booking));
        send("player.events", UUID.randomUUID().toString(), "QuotaReserved.v1", reserved(booking));

        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> outboxTypes(booking).contains("PaymentsFailed.v1"));
        assertThat(chargeStatuses(booking)).containsExactly("REFUNDED", "REFUNDED", "DECLINED");   // ana, ben, carla
    }

    @Test
    void chargesNothingForABookingThatFailedFirst() throws Exception {
        UUID booking = UUID.randomUUID();

        send("booking.events", UUID.randomUUID().toString(), "DoublesBookingFailed.v1", """
                {"bookingId":"%s","sagaType":"anthology","reason":"HOLD_EXPIRED","playerIds":["ana"],
                 "occurredAt":"2026-11-25T10:00:00Z"}""".formatted(booking));
        send("booking.events", UUID.randomUUID().toString(), "DoublesBookingRequested.v1", requested(booking));
        send("player.events", UUID.randomUUID().toString(), "QuotaReserved.v1", reserved(booking));
        UUID marker = UUID.randomUUID();
        send("booking.events", UUID.randomUUID().toString(), "DoublesBookingRequested.v1", requested(marker));
        send("player.events", UUID.randomUUID().toString(), "QuotaReserved.v1", reserved(marker));

        Awaitility.await().atMost(Duration.ofSeconds(10)).until(() -> outboxTypes(marker).contains("PaymentsCompleted.v1"));
        assertThat(chargeStatuses(booking)).isEmpty();
        assertThat(outboxTypes(booking)).isEmpty();
    }

    private void send(String topic, String eventId, String type, String value) {
        kafka.produceStrings().fromRecords(new ProducerRecord<>(topic, null, UUID.randomUUID().toString(), value,
                List.of(new RecordHeader("id", eventId.getBytes(StandardCharsets.UTF_8)),
                        new RecordHeader("eventType", type.getBytes(StandardCharsets.UTF_8)))))
                .awaitCompletion();
    }

    private static String requested(UUID booking) {
        String participants = PLAYERS.stream().map(p -> "{\"playerId\":\"%s\",\"shareCents\":600}".formatted(p))
                .collect(Collectors.joining(","));
        return """
                {"bookingId":"%s","sagaType":"anthology","courtId":"clay-1","startsAt":"2026-12-24T09:00:00Z",
                 "endsAt":"2026-12-24T10:00:00Z","holdExpiresAt":"2026-11-25T10:05:00Z","priceCents":2400,
                 "participants":[%s],"occurredAt":"2026-11-25T10:00:00Z"}""".formatted(booking, participants);
    }

    private static String reserved(UUID booking) {
        return """
                {"bookingId":"%s","sagaType":"anthology","playerIds":["ana","ben","carla","dan"],
                 "occurredAt":"2026-11-25T10:00:01Z"}""".formatted(booking);
    }

    private List<String> chargeStatuses(UUID booking) {
        return given().queryParam("bookingId", booking.toString()).get("/charges").then().extract().jsonPath()
                .getList("status", String.class);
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
