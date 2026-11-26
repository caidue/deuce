package io.github.caidue.deuce.booking.adapter;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import io.github.caidue.deuce.booking.TestSlots;
import io.github.caidue.deuce.booking.application.command.port.SagaOrchestrator;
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
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.awaitility.Awaitility;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@TestProfile(DoublesBookingTest.KeepOutboxRows.class)
class DoublesBookingTest {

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
        kafka.close();
    }

    // ---- The saga switch ----------------------------------------------------------------------

    @Test
    void theHeaderSelectsTheSagaVariant() {
        given().contentType(ContentType.JSON).body(request("clay-1", TestSlots.at(TestSlots.freshDay(), 9)))
                .post("/doubles-bookings").then().statusCode(400).body("type", equalTo("UNKNOWN_SAGA_TYPE"));
        given().contentType(ContentType.JSON).header("X-Saga-Type", "time-machine")
                .body(request("clay-1", TestSlots.at(TestSlots.freshDay(), 9)))
                .post("/doubles-bookings").then().statusCode(400).body("type", equalTo("UNKNOWN_SAGA_TYPE"));
        given().contentType(ContentType.JSON).header("X-Saga-Type", "anthology")
                .body(request("clay-1", TestSlots.at(TestSlots.freshDay(), 9)))
                .post("/doubles-bookings").then().statusCode(202).body("sagaType", equalTo("anthology"));
    }

    // ---- Anthology: booking-service's part of the choreography -----------------------------------

    @Test
    void anthologyHoldsAndRequestsParticipants() throws Exception {
        String booking = anthology("clay-1", TestSlots.at(TestSlots.freshDay(), 10));

        given().get("/doubles-bookings/" + booking).then().statusCode(200)
                .body("status", equalTo("PENDING"))
                .body("playerIds", contains(PLAYERS.toArray()))
                .body("priceCents", equalTo(2400));
        assertThat(outboxTypes(booking)).containsExactly("DoublesBookingRequested.v1");
    }

    @Test
    void anthologyConfirmsWhenPaymentsComplete() throws Exception {
        String booking = anthology("clay-2", TestSlots.at(TestSlots.freshDay(), 10));

        send("payment.events", "PaymentsCompleted.v1", """
                {"bookingId":"%s","sagaType":"anthology","charges":[],"occurredAt":"2026-11-25T10:00:00Z"}"""
                .formatted(booking));

        awaitStatus(booking, "CONFIRMED");
        assertThat(outboxTypes(booking)).containsExactly("DoublesBookingRequested.v1", "DoublesBookingConfirmed.v1");
        try (SagaStepsProbe steps = new SagaStepsProbe()) {
            steps.awaitExactly(booking, "HOLD_SLOT", "CONFIRM_BOOKING");
        }
    }

    @Test
    void anthologyFailsAndFreesTheSlotWhenQuotaIsRejectedOrPaymentDeclined() throws Exception {
        Instant ten = TestSlots.at(TestSlots.freshDay(), 10);
        String rejected = anthology("padel-1", ten);
        send("player.events", "QuotaRejected.v1", """
                {"bookingId":"%s","sagaType":"anthology","playerId":"gus","reason":"NO_MEMBERSHIP",
                 "occurredAt":"2026-11-25T10:00:00Z"}""".formatted(rejected));
        awaitStatus(rejected, "FAILED");
        given().get("/doubles-bookings/" + rejected).then().body("failureReason", equalTo("QUOTA_REJECTED"));

        String declined = anthology("padel-1", ten);   // the slot is free again
        send("payment.events", "PaymentsFailed.v1", """
                {"bookingId":"%s","sagaType":"anthology","playerId":"carla","reason":"PAYMENT_DECLINED",
                 "occurredAt":"2026-11-25T10:00:00Z"}""".formatted(declined));
        awaitStatus(declined, "FAILED");
        assertThat(outboxTypes(declined)).containsExactly("DoublesBookingRequested.v1", "DoublesBookingFailed.v1");
        try (SagaStepsProbe steps = new SagaStepsProbe()) {
            steps.awaitExactly(declined, "HOLD_SLOT", "FAIL_BOOKING");
        }
    }

    // ---- Fairy Tale and Horror Story (ADR 0012) -----------------------------------------------------

    @Test
    void fairyTaleHoldsStartsTheOrchestratorAndAnswersPending() {
        String booking = given().contentType(ContentType.JSON).header("X-Saga-Type", "fairy-tale")
                .body(request("indoor-1", TestSlots.at(TestSlots.freshDay(), 12)))
                .post("/doubles-bookings").then().statusCode(202).body("status", equalTo("PENDING"))
                .extract().path("bookingId");

        assertThat(FakeSagaOrchestrator.STARTED).contains(UUID.fromString(booking));
        given().get("/doubles-bookings/" + booking).then().statusCode(200).body("sagaType", equalTo("fairy-tale"))
                .body("status", equalTo("PENDING"));
    }

    @Test
    void horrorStoryWaitsForTheChoreography() throws Exception {
        Instant slot = TestSlots.at(TestSlots.freshDay(), 13);
        java.util.concurrent.CompletableFuture<io.restassured.response.ValidatableResponse> answer =
                java.util.concurrent.CompletableFuture.supplyAsync(() -> given().contentType(ContentType.JSON)
                        .header("X-Saga-Type", "horror-story").body(request("clay-2", slot))
                        .post("/doubles-bookings").then());
        String booking = Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> heldBooking("clay-2", slot),
                java.util.Objects::nonNull);
        send("payment.events", "PaymentsCompleted.v1", """
                {"bookingId":"%s","sagaType":"horror-story","charges":[],"occurredAt":"2026-11-25T10:00:00Z"}"""
                .formatted(booking));

        answer.get(10, java.util.concurrent.TimeUnit.SECONDS).statusCode(201).body("status", equalTo("CONFIRMED"));
    }

    @Test
    void horrorStoryGivesUpWhenTheWaitRunsOut() throws Exception {
        String booking = given().contentType(ContentType.JSON).header("X-Saga-Type", "horror-story")
                .body(request("padel-1", TestSlots.at(TestSlots.freshDay(), 14)))
                .post("/doubles-bookings").then().statusCode(409)
                .body("status", equalTo("FAILED")).body("failureReason", equalTo("TIMED_OUT"))
                .extract().path("bookingId");

        assertThat(outboxTypes(booking)).containsExactly("DoublesBookingRequested.v1", "DoublesBookingFailed.v1");
    }

    @Test
    void phoneTagFailsTheBookingWhenTheChainRefuses() {
        given().contentType(ContentType.JSON).header("X-Saga-Type", "phone-tag")
                .body(request("indoor-1", TestSlots.at(TestSlots.freshDay(), 15)))
                .post("/doubles-bookings").then().statusCode(409)
                .body("status", equalTo("FAILED")).body("failureReason", equalTo("QUOTA_REJECTED"));
    }

    @Test
    void timeTravelAnswersPendingAndRunsTheChainLater() {
        String booking = given().contentType(ContentType.JSON).header("X-Saga-Type", "time-travel")
                .body(request("indoor-1", TestSlots.at(TestSlots.freshDay(), 16)))
                .post("/doubles-bookings").then().statusCode(202).body("status", equalTo("PENDING"))
                .extract().path("bookingId");

        awaitStatus(booking, "FAILED");
        given().get("/doubles-bookings/" + booking).then().body("failureReason", equalTo("QUOTA_REJECTED"));
    }

    /** The id of the doubles booking that holds the slot, or null while there is none. */
    private String heldBooking(String court, Instant slot) throws Exception {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT id FROM booking WHERE court_id = ? AND starts_at = ? AND status = 'HELD'")) {
            select.setString(1, court);
            select.setObject(2, slot.atOffset(java.time.ZoneOffset.UTC));
            try (ResultSet rows = select.executeQuery()) {
                return rows.next() ? rows.getString(1) : null;
            }
        }
    }

    // ---- Orchestrated: the participant API --------------------------------------------------------

    @Test
    void participantApiHoldsConfirmsAndFailsIdempotently() {
        LocalSlot slot = new LocalSlot("indoor-1", TestSlots.at(TestSlots.freshDay(), 10));
        UUID booking = UUID.randomUUID();

        hold(booking, slot).statusCode(200).body("priceCents", equalTo(3200)).body("shares", hasSize(4))
                .body("shares[0].amountCents", equalTo(800));
        hold(booking, slot).statusCode(200);   // retried step
        given().post("/internal/doubles-bookings/%s/confirmation".formatted(booking)).then().statusCode(200)
                .body("status", equalTo("CONFIRMED"));
        given().post("/internal/doubles-bookings/%s/confirmation".formatted(booking)).then().statusCode(200);
        fail(booking).statusCode(409).body("type", equalTo("INVALID_STATE"));

        UUID other = UUID.randomUUID();
        LocalSlot later = new LocalSlot("indoor-1", slot.startsAt().plus(Duration.ofHours(1)));
        hold(other, later).statusCode(200);
        fail(other).statusCode(200).body("status", equalTo("FAILED")).body("failureReason", equalTo("PAYMENT_DECLINED"));
        fail(other).statusCode(200);
        given().post("/internal/doubles-bookings/%s/confirmation".formatted(other)).then().statusCode(409)
                .body("type", equalTo("PAYMENT_DECLINED"));
        hold(UUID.randomUUID(), later).statusCode(200);   // the slot is free again
        try (SagaStepsProbe steps = new SagaStepsProbe()) {   // retried and repeated calls report nothing
            steps.awaitExactly(booking, "HOLD_SLOT", "CONFIRM_BOOKING");
            steps.awaitExactly(other, "HOLD_SLOT", "FAIL_BOOKING");
        }
    }

    // ---- Epic: booking-service hands over to the orchestrator and waits ---------------------------

    @Test
    void epicReturnsTheOrchestratorsOutcome() {
        FakeSagaOrchestrator.NEXT.set(new SagaOrchestrator.Outcome("CONFIRMED", Optional.empty()));
        given().contentType(ContentType.JSON).header("X-Saga-Type", "epic")
                .body(request("clay-1", TestSlots.at(TestSlots.freshDay(), 11)))
                .post("/doubles-bookings").then().statusCode(201).body("status", equalTo("CONFIRMED"));

        FakeSagaOrchestrator.NEXT.set(new SagaOrchestrator.Outcome("FAILED", Optional.of("PAYMENT_DECLINED")));
        given().contentType(ContentType.JSON).header("X-Saga-Type", "epic")
                .body(request("clay-1", TestSlots.at(TestSlots.freshDay(), 11)))
                .post("/doubles-bookings").then().statusCode(409).body("failureReason", equalTo("PAYMENT_DECLINED"));

        FakeSagaOrchestrator.NEXT.set(new SagaOrchestrator.Outcome("PENDING", Optional.empty()));
        given().contentType(ContentType.JSON).header("X-Saga-Type", "epic")
                .body(request("clay-1", TestSlots.at(TestSlots.freshDay(), 11)))
                .post("/doubles-bookings").then().statusCode(504).body("status", equalTo("PENDING"));
    }

    // ---- Helpers ----------------------------------------------------------------------------------

    record LocalSlot(String court, Instant startsAt) {}

    private static Map<String, Object> request(String court, Instant startsAt) {
        return Map.of("courtId", court, "startsAt", startsAt.toString(), "playerIds", PLAYERS);
    }

    private static String anthology(String court, Instant startsAt) {
        return given().contentType(ContentType.JSON).header("X-Saga-Type", "anthology").body(request(court, startsAt))
                .post("/doubles-bookings").then().statusCode(202).body("status", equalTo("PENDING"))
                .extract().path("bookingId");
    }

    private static io.restassured.response.ValidatableResponse hold(UUID booking, LocalSlot slot) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("bookingId", booking.toString(), "sagaType", "epic", "courtId", slot.court(),
                        "startsAt", slot.startsAt().toString(), "playerIds", PLAYERS))
                .post("/internal/doubles-bookings").then();
    }

    private static io.restassured.response.ValidatableResponse fail(UUID booking) {
        return given().contentType(ContentType.JSON).body(Map.of("reason", "PAYMENT_DECLINED"))
                .post("/internal/doubles-bookings/%s/failure".formatted(booking)).then();
    }

    private static void awaitStatus(String booking, String status) {
        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                given().get("/doubles-bookings/" + booking).then().body("status", equalTo(status)));
    }

    private void send(String topic, String type, String value) {
        kafka.produceStrings().fromRecords(new ProducerRecord<>(topic, null, UUID.randomUUID().toString(), value,
                List.of(new RecordHeader("id", UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8)),
                        new RecordHeader("eventType", type.getBytes(StandardCharsets.UTF_8)))))
                .awaitCompletion();
    }

    private List<String> outboxTypes(String booking) throws Exception {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT type FROM outbox_event WHERE aggregateid = ? ORDER BY timestamp")) {
            statement.setString(1, booking);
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
