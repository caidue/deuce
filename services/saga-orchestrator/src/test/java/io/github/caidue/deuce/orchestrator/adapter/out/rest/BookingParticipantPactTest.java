package io.github.caidue.deuce.orchestrator.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonArray;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.github.caidue.deuce.orchestrator.application.saga.Hold;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008): what saga-orchestrator needs from booking-service's participant API, through
 * the real adapter and its generated REST client. A hold answers the shares to charge, a taken slot answers 409 with
 * its type (a business answer the saga ends on), confirming and failing a held booking answer 200.
 * Writes contracts/pacts/saga-orchestrator-booking-service.json, which booking-service verifies.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "booking-service", port = "9101", pactVersion = PactSpecVersion.V3)
class BookingParticipantPactTest {

    private static final String JSON = "application/json";
    private static final String INSTANT = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";
    private static final List<String> PLAYERS = List.of("lab-pact-ana", "lab-pact-ben", "lab-pact-carla", "lab-pact-dan");
    private static final UUID HOLD = UUID.fromString("e3c3d4e5-0000-4000-8000-000000000010");
    private static final UUID TAKEN = UUID.fromString("e3c3d4e5-0000-4000-8000-000000000011");
    private static final UUID CONFIRMED = UUID.fromString("e3c3d4e5-0000-4000-8000-000000000001");
    private static final UUID FAILED = UUID.fromString("e3c3d4e5-0000-4000-8000-000000000002");

    @Inject
    RestBookingParticipant booking;

    private static PactDslJsonBody holdRequest(UUID booking, String court, String startsAt) {
        PactDslJsonBody body = new PactDslJsonBody().uuid("bookingId", booking).stringValue("sagaType", "epic")
                .stringValue("courtId", court).stringMatcher("startsAt", INSTANT, startsAt);
        PactDslJsonArray players = body.array("playerIds");
        PLAYERS.forEach(players::stringValue);
        return (PactDslJsonBody) players.closeArray();
    }

    @Pact(consumer = "saga-orchestrator")
    RequestResponsePact hold(PactDslWithProvider builder) {
        PactDslJsonBody held = new PactDslJsonBody().uuid("bookingId", HOLD)
                .stringMatcher("slotEndsAt", INSTANT, "2031-01-06T09:00:00Z")
                .stringMatcher("holdExpiresAt", INSTANT, "2026-11-27T10:05:00Z").integerType("priceCents", 2400L);
        held.minArrayLike("shares", 1).stringType("playerId", "lab-pact-ana").integerType("amountCents", 600L)
                .closeObject().closeArray();
        return builder
                .uponReceiving("a doubles hold for four players")
                .method("POST").path("/internal/doubles-bookings").headers(Map.of("Content-Type", JSON))
                .body(holdRequest(HOLD, "clay-1", "2031-01-06T08:00:00Z"))
                .willRespondWith().status(200).body(held)
                .toPact();
    }

    @Pact(consumer = "saga-orchestrator")
    RequestResponsePact slotTaken(PactDslWithProvider builder) {
        return builder
                .given("clay-2 at 2030-06-04T08:00:00Z is held")
                .uponReceiving("a doubles hold for a slot that is held")
                .method("POST").path("/internal/doubles-bookings").headers(Map.of("Content-Type", JSON))
                .body(holdRequest(TAKEN, "clay-2", "2030-06-04T08:00:00Z"))
                .willRespondWith().status(409).headers(Map.of("Content-Type", "application/problem+json"))
                .body(new PactDslJsonBody().stringValue("type", "SLOT_HELD"))
                .toPact();
    }

    @Pact(consumer = "saga-orchestrator")
    RequestResponsePact confirm(PactDslWithProvider builder) {
        return builder
                .given("doubles booking e3c3d4e5-0000-4000-8000-000000000001 is held")
                .uponReceiving("the confirmation of a held doubles booking")
                .method("POST").path("/internal/doubles-bookings/" + CONFIRMED + "/confirmation")
                .willRespondWith().status(200)
                .toPact();
    }

    @Pact(consumer = "saga-orchestrator")
    RequestResponsePact fail(PactDslWithProvider builder) {
        return builder
                .given("doubles booking e3c3d4e5-0000-4000-8000-000000000002 is held")
                .uponReceiving("the failure of a held doubles booking")
                .method("POST").path("/internal/doubles-bookings/" + FAILED + "/failure")
                .headers(Map.of("Content-Type", JSON))
                .body(new PactDslJsonBody().stringValue("reason", "PAYMENT_DECLINED"))
                .willRespondWith().status(200)
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "hold")
    void aHoldNamesTheSharesToCharge() {
        Hold hold = booking.hold(new SagaRequest(HOLD, "epic", "clay-1", Instant.parse("2031-01-06T08:00:00Z"), PLAYERS),
                "epic");

        assertThat(hold.held()).isTrue();
        assertThat(hold.shares()).isNotEmpty();
    }

    @Test
    @PactTestFor(pactMethod = "slotTaken")
    void aTakenSlotIsABusinessAnswer() {
        Hold hold = booking.hold(new SagaRequest(TAKEN, "epic", "clay-2", Instant.parse("2030-06-04T08:00:00Z"), PLAYERS),
                "epic");

        assertThat(hold.held()).isFalse();
        assertThat(hold.rejection()).isEqualTo("SLOT_HELD");
    }

    @Test
    @PactTestFor(pactMethod = "confirm")
    void confirmsAHeldBooking() {
        assertThat(booking.confirm(CONFIRMED)).isEqualTo(StepResult.ok());
    }

    @Test
    @PactTestFor(pactMethod = "fail")
    void failsAHeldBooking() {
        booking.fail(FAILED, "PAYMENT_DECLINED");
    }
}
