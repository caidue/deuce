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
 * Consumer-driven contract (ADR 0008): what saga-orchestrator needs from player-service, through the real adapter and
 * its generated REST client. A reservation answers 200, a player who may not book answers 409 with the reason (a
 * business answer the saga compensates), and a release always succeeds.
 * Writes contracts/pacts/saga-orchestrator-player-service.json, which player-service verifies.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "player-service", port = "9102", pactVersion = PactSpecVersion.V3)
class PlayerParticipantPactTest {

    private static final String JSON = "application/json";
    private static final String INSTANT = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";
    private static final UUID RESERVED = UUID.fromString("e4d4e5f6-0000-4000-8000-000000000001");
    private static final UUID REJECTED = UUID.fromString("e4d4e5f6-0000-4000-8000-000000000002");
    private static final UUID RELEASED = UUID.fromString("e4d4e5f6-0000-4000-8000-000000000003");
    private static final List<String> MEMBERS = List.of("pact-ana", "pact-ben", "pact-carla", "pact-dan");
    private static final List<String> WITH_GUS = List.of("pact-ana", "pact-ben", "pact-carla", "pact-gus");

    @Inject
    RestPlayerParticipant players;

    private static PactDslJsonBody reservation(UUID booking, List<String> playerIds) {
        PactDslJsonBody body = new PactDslJsonBody().uuid("bookingId", booking).stringValue("sagaType", "epic")
                .stringMatcher("slotEndsAt", INSTANT, "2031-01-06T09:00:00Z");
        PactDslJsonArray array = body.array("playerIds");
        playerIds.forEach(array::stringValue);
        return (PactDslJsonBody) array.closeArray();
    }

    @Pact(consumer = "saga-orchestrator")
    RequestResponsePact reserve(PactDslWithProvider builder) {
        return builder
                .given("players pact-ana, pact-ben, pact-carla and pact-dan are members")
                .uponReceiving("a quota reservation for four members")
                .method("POST").path("/quota-reservations").headers(Map.of("Content-Type", JSON))
                .body(reservation(RESERVED, MEMBERS))
                .willRespondWith().status(200)
                .toPact();
    }

    @Pact(consumer = "saga-orchestrator")
    RequestResponsePact rejected(PactDslWithProvider builder) {
        return builder
                .given("players pact-ana, pact-ben, pact-carla are members and pact-gus has no membership")
                .uponReceiving("a quota reservation with a player without membership")
                .method("POST").path("/quota-reservations").headers(Map.of("Content-Type", JSON))
                .body(reservation(REJECTED, WITH_GUS))
                .willRespondWith().status(409).headers(Map.of("Content-Type", "application/problem+json"))
                .body(new PactDslJsonBody().stringValue("type", "NO_MEMBERSHIP"))
                .toPact();
    }

    @Pact(consumer = "saga-orchestrator")
    RequestResponsePact release(PactDslWithProvider builder) {
        return builder
                .uponReceiving("the release of a quota reservation")
                .method("DELETE").path("/quota-reservations/" + RELEASED)
                .willRespondWith().status(204)
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "reserve")
    void reservesTheQuota() {
        assertThat(players.reserveQuota(RESERVED, MEMBERS, Instant.parse("2031-01-06T09:00:00Z"), "epic"))
                .isEqualTo(StepResult.ok());
    }

    @Test
    @PactTestFor(pactMethod = "rejected")
    void aPlayerWithoutMembershipIsABusinessAnswer() {
        assertThat(players.reserveQuota(REJECTED, WITH_GUS, Instant.parse("2031-01-06T09:00:00Z"), "epic"))
                .isEqualTo(StepResult.rejected("NO_MEMBERSHIP"));
    }

    @Test
    @PactTestFor(pactMethod = "release")
    void releasesTheQuota() {
        players.releaseQuota(RELEASED);
    }
}
