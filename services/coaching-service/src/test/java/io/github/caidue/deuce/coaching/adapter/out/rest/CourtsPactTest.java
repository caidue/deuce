package io.github.caidue.deuce.coaching.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.github.caidue.deuce.coaching.application.saga.CourtHold;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008, ADR 0018): the court of a lesson through booking-service's singles API. The
 * booking ids are the server's, so the states hand them over. Writes contracts/pacts/coaching-service-booking-service.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "booking-service", port = "9101", pactVersion = PactSpecVersion.V3)
class CourtsPactTest {

    private static final String INSTANT = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";
    private static final UUID EXAMPLE = UUID.fromString("7a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d");

    @Inject
    RestCourtDesk courts;

    private static final UUID FREE_HOLD = UUID.fromString("7a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c40");
    private static final UUID TAKEN_HOLD = UUID.fromString("7a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c41");
    private static final UUID REPEATED_HOLD = UUID.fromString("7a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c42");

    private static PactDslJsonBody hold(UUID booking, String startsAt) {
        return new PactDslJsonBody().stringValue("bookingId", booking.toString()).stringValue("courtId", "clay-1")
                .stringValue("startsAt", startsAt).stringValue("playerId", "pact-learner");
    }

    @Pact(consumer = "coaching-service")
    RequestResponsePact holdsTheCourt(PactDslWithProvider builder) {
        return builder
                .given("clay-1 at 2031-03-04T09:00:00Z is free")
                .uponReceiving("a hold of the court of a lesson")
                .method("POST").path("/bookings").headers(Map.of("Content-Type", "application/json"))
                .body(hold(FREE_HOLD, "2031-03-04T09:00:00Z"))
                .willRespondWith().status(201)
                .body(new PactDslJsonBody().stringValue("bookingId", FREE_HOLD.toString())
                        .stringMatcher("holdExpiresAt", INSTANT, "2030-06-01T10:05:00Z"))
                .toPact();
    }

    @Pact(consumer = "coaching-service")
    RequestResponsePact repeatsTheHold(PactDslWithProvider builder) {
        return builder
                .given("booking 7a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c42 holds clay-1 at 2031-03-04T11:00:00Z for pact-learner")
                .uponReceiving("a hold of a lesson's court repeated after a crash")
                .method("POST").path("/bookings").headers(Map.of("Content-Type", "application/json"))
                .body(hold(REPEATED_HOLD, "2031-03-04T11:00:00Z"))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().stringValue("bookingId", REPEATED_HOLD.toString())
                        .stringMatcher("holdExpiresAt", INSTANT, "2030-06-01T10:05:00Z"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "repeatsTheHold")
    void aRepeatedHoldGetsTheSameBooking() {
        assertThat(courts.hold(REPEATED_HOLD, "clay-1", Instant.parse("2031-03-04T11:00:00Z"), "pact-learner"))
                .isEqualTo(CourtHold.held(REPEATED_HOLD));
    }

    @Pact(consumer = "coaching-service")
    RequestResponsePact courtTaken(PactDslWithProvider builder) {
        return builder
                .given("clay-1 at 2031-03-04T10:00:00Z is booked")
                .uponReceiving("a hold of a court someone else booked")
                .method("POST").path("/bookings").headers(Map.of("Content-Type", "application/json"))
                .body(hold(TAKEN_HOLD, "2031-03-04T10:00:00Z"))
                .willRespondWith().status(409).headers(Map.of("Content-Type", "application/problem+json"))
                .body(new PactDslJsonBody().stringValue("type", "SLOT_BOOKED"))
                .toPact();
    }

    @Pact(consumer = "coaching-service")
    RequestResponsePact confirmsTheCourt(PactDslWithProvider builder) {
        return builder
                .given("a singles booking is held")
                .uponReceiving("a confirmation of the court of a lesson")
                .method("POST").pathFromProviderState("/bookings/${bookingId}/confirmation",
                        "/bookings/" + EXAMPLE + "/confirmation")
                .willRespondWith().status(204)
                .toPact();
    }

    @Pact(consumer = "coaching-service")
    RequestResponsePact cancelsTheCourt(PactDslWithProvider builder) {
        return builder
                .given("a singles booking is confirmed")
                .uponReceiving("a cancellation of the court of a failed lesson")
                .method("POST").pathFromProviderState("/bookings/${bookingId}/cancellation",
                        "/bookings/" + EXAMPLE + "/cancellation")
                .willRespondWith().status(204)
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "holdsTheCourt")
    void holdsTheCourt() {
        assertThat(courts.hold(FREE_HOLD, "clay-1", Instant.parse("2031-03-04T09:00:00Z"), "pact-learner"))
                .isEqualTo(CourtHold.held(FREE_HOLD));
    }

    @Test
    @PactTestFor(pactMethod = "courtTaken")
    void aTakenCourtIsABusinessAnswer() {
        assertThat(courts.hold(TAKEN_HOLD, "clay-1", Instant.parse("2031-03-04T10:00:00Z"), "pact-learner"))
                .isEqualTo(CourtHold.rejected("SLOT_BOOKED"));
    }

    @Test
    @PactTestFor(pactMethod = "confirmsTheCourt")
    void confirmsTheCourt() {
        assertThat(courts.confirm(EXAMPLE)).isEqualTo(StepResult.ok());
    }

    @Test
    @PactTestFor(pactMethod = "cancelsTheCourt")
    void cancelsTheCourt() {
        courts.cancel(EXAMPLE);
    }
}
