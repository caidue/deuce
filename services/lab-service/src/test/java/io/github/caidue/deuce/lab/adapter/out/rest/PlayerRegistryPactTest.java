package io.github.caidue.deuce.lab.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008): lab-service registers fresh players and asks whether a booking still holds
 * quota; it reads 404 as "released". Writes contracts/pacts/lab-service-player-service.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "player-service", port = "9102", pactVersion = PactSpecVersion.V3)
class PlayerRegistryPactTest {

    private static final UUID RUN = UUID.fromString("a1b2c3d4-0000-4000-8000-000000000001");
    private static final UUID RESERVED = UUID.fromString("7d2c1b0a-9e8f-4a7b-8c6d-5e4f3a2b1c01");
    private static final UUID RELEASED = UUID.fromString("7d2c1b0a-9e8f-4a7b-8c6d-5e4f3a2b1c02");

    @Inject
    RestPlayerRegistry players;

    @Pact(consumer = "lab-service")
    RequestResponsePact registerRated(PactDslWithProvider builder) {
        return builder
                .uponReceiving("the registration of a rated lab player")
                .method("PUT").path("/players/lab-a1b2c3d4-ana")
                .headers(Map.of("Content-Type", "application/json"))
                .body(new PactDslJsonBody().stringValue("name", "Ana (lab a1b2c3d4)").stringValue("membership", "MEMBER")
                        .integerType("rating", 1640))
                .willRespondWith().status(204)
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact register(PactDslWithProvider builder) {
        return builder
                .uponReceiving("the registration of a lab player")
                .method("PUT").path("/players/lab-a1b2c3d4-ana")
                .headers(Map.of("Content-Type", "application/json"))
                .body(new PactDslJsonBody().stringValue("name", "Ana (lab a1b2c3d4)").stringValue("membership", "MEMBER"))
                .willRespondWith().status(204)
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact reserved(PactDslWithProvider builder) {
        return builder
                .given("booking 7d2c1b0a-9e8f-4a7b-8c6d-5e4f3a2b1c01 holds quota")
                .uponReceiving("a request for a quota reservation that exists")
                .method("GET").path("/quota-reservations/" + RESERVED)
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("bookingId", RESERVED))
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact released(PactDslWithProvider builder) {
        return builder
                .uponReceiving("a request for a quota reservation that does not exist")
                .method("GET").path("/quota-reservations/" + RELEASED)
                .willRespondWith().status(404)
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "register")
    void registersFreshPlayers() {
        assertThat(players.registerFresh(RUN, List.of("MEMBER"))).containsExactly("lab-a1b2c3d4-ana");
    }

    @Test
    @PactTestFor(pactMethod = "reserved")
    void seesAReservation() {
        assertThat(players.quotaReserved(RESERVED)).isTrue();
    }

    @Test
    @PactTestFor(pactMethod = "released")
    void readsNotFoundAsReleased() {
        assertThat(players.quotaReserved(RELEASED)).isFalse();
    }

    @Test
    @PactTestFor(pactMethod = "registerRated")
    void registersRatedPlayers() {
        assertThat(players.registerRated(RUN, List.of(1640))).containsExactly("lab-a1b2c3d4-ana");
    }
}
