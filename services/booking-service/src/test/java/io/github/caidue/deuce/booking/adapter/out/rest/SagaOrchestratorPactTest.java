package io.github.caidue.deuce.booking.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonArray;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.github.caidue.deuce.booking.application.command.port.SagaOrchestrator;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.PlayerId;
import io.github.caidue.deuce.booking.domain.Slot;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008): how booking-service starts the orchestrated sagas (ADR 0010, ADR 0012), through
 * the real adapter and its generated REST client. Epic answers the outcome; Fairy Tale and Parallel answer once
 * started. Fantasy Fiction is not pinned here: its other answer, 504, would need the orchestrator's full wait.
 * Writes contracts/pacts/booking-service-saga-orchestrator.json, which saga-orchestrator verifies.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "saga-orchestrator", port = "9104", pactVersion = PactSpecVersion.V3)
class SagaOrchestratorPactTest {

    private static final String JSON = "application/json";
    private static final String INSTANT = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";
    private static final String STARTS_AT = "2031-02-03T08:00:00Z";
    private static final UUID CONFIRMED = UUID.fromString("f5e6a7b8-0000-4000-8000-000000000001");
    private static final UUID DECLINED = UUID.fromString("f5e6a7b8-0000-4000-8000-000000000002");
    private static final UUID FAIRY_TALE = UUID.fromString("f5e6a7b8-0000-4000-8000-000000000003");
    private static final UUID PARALLEL = UUID.fromString("f5e6a7b8-0000-4000-8000-000000000004");
    private static final List<String> MEMBERS = List.of("ana", "ben", "carla", "dan");
    private static final List<String> WITH_BROKE = List.of("ana", "ben", "broke", "dan");

    @Inject
    RestSagaOrchestrator orchestrator;

    private static PactDslJsonBody request(UUID booking, List<String> players) {
        PactDslJsonBody body = new PactDslJsonBody().uuid("bookingId", booking).stringValue("courtId", "clay-1")
                .stringMatcher("startsAt", INSTANT, STARTS_AT);
        PactDslJsonArray array = body.array("playerIds");
        players.forEach(array::stringValue);
        return (PactDslJsonBody) array.closeArray();
    }

    @Pact(consumer = "booking-service")
    RequestResponsePact epicConfirmed(PactDslWithProvider builder) {
        return builder
                .uponReceiving("an Epic saga for four players")
                .method("POST").path("/sagas/epic").headers(Map.of("Content-Type", JSON))
                .body(request(CONFIRMED, MEMBERS))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("bookingId", CONFIRMED).stringValue("status", "CONFIRMED"))
                .toPact();
    }

    @Pact(consumer = "booking-service")
    RequestResponsePact epicDeclined(PactDslWithProvider builder) {
        return builder
                .given("the payment provider declines player broke")
                .uponReceiving("an Epic saga whose payment is declined")
                .method("POST").path("/sagas/epic").headers(Map.of("Content-Type", JSON))
                .body(request(DECLINED, WITH_BROKE))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("bookingId", DECLINED).stringValue("status", "FAILED")
                        .stringValue("failureReason", "PAYMENT_DECLINED"))
                .toPact();
    }

    @Pact(consumer = "booking-service")
    RequestResponsePact fairyTale(PactDslWithProvider builder) {
        return builder
                .uponReceiving("the start of a Fairy Tale saga")
                .method("POST").path("/sagas/fairy-tale").headers(Map.of("Content-Type", JSON))
                .body(request(FAIRY_TALE, MEMBERS))
                .willRespondWith().status(200)
                .toPact();
    }

    @Pact(consumer = "booking-service")
    RequestResponsePact parallel(PactDslWithProvider builder) {
        PactDslJsonBody body = request(PARALLEL, MEMBERS).stringMatcher("slotEndsAt", INSTANT, "2031-02-03T09:00:00Z");
        body.minArrayLike("shares", 1).stringType("playerId", "ana").integerType("amountCents", 600L)
                .closeObject().closeArray();
        return builder
                .uponReceiving("the start of a Parallel saga with booking-service's hold")
                .method("POST").path("/sagas/parallel").headers(Map.of("Content-Type", JSON))
                .body(body)
                .willRespondWith().status(200)
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "epicConfirmed")
    void epicAnswersTheOutcome() {
        assertThat(orchestrator.run(sagaRequest(CONFIRMED, MEMBERS)))
                .isEqualTo(new SagaOrchestrator.Outcome("CONFIRMED", Optional.empty()));
    }

    @Test
    @PactTestFor(pactMethod = "epicDeclined")
    void epicAnswersAFailureWithItsReason() {
        assertThat(orchestrator.run(sagaRequest(DECLINED, WITH_BROKE)))
                .isEqualTo(new SagaOrchestrator.Outcome("FAILED", Optional.of("PAYMENT_DECLINED")));
    }

    @Test
    @PactTestFor(pactMethod = "fairyTale")
    void startsAFairyTale() {
        orchestrator.start(sagaRequest(FAIRY_TALE, MEMBERS));
    }

    @Test
    @PactTestFor(pactMethod = "parallel")
    void startsAParallelSagaFromTheHold() {
        Booking held = Booking.holdDoubles(new BookingId(PARALLEL), new Slot(new CourtId("clay-1"), Instant.parse(STARTS_AT)),
                MEMBERS.stream().map(PlayerId::new).toList(), 2400, "parallel", Instant.parse(STARTS_AT), Instant.now());
        orchestrator.startAsync(held);
    }

    private static SagaOrchestrator.Request sagaRequest(UUID booking, List<String> players) {
        return new SagaOrchestrator.Request(new BookingId(booking), new CourtId("clay-1"), Instant.parse(STARTS_AT),
                players.stream().map(PlayerId::new).toList());
    }
}
