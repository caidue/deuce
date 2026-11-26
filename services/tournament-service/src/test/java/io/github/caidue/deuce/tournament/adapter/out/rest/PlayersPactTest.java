package io.github.caidue.deuce.tournament.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.github.caidue.deuce.tournament.domain.Entrant;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008, ADR 0017): an entrant's membership and rating. Writes
 * contracts/pacts/tournament-service-player-service.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "player-service", port = "9102", pactVersion = PactSpecVersion.V3)
class PlayersPactTest {

    @Inject
    RestPlayers players;

    @Pact(consumer = "tournament-service")
    RequestResponsePact ratedMember(PactDslWithProvider builder) {
        return builder
                .given("player pact-rated is a member with rating 1840")
                .uponReceiving("a request for a rated member")
                .method("GET").path("/players/pact-rated")
                .willRespondWith().status(200)
                .headers(Map.of("Content-Type", "application/json"))
                .body(new PactDslJsonBody().stringValue("id", "pact-rated").stringValue("membership", "MEMBER")
                        .integerType("rating", 1840))
                .toPact();
    }

    @Pact(consumer = "tournament-service")
    RequestResponsePact unknownPlayer(PactDslWithProvider builder) {
        return builder
                .given("there is no player pact-nobody")
                .uponReceiving("a request for an unknown player")
                .method("GET").path("/players/pact-nobody")
                .willRespondWith().status(404)
                .headers(Map.of("Content-Type", "application/problem+json"))
                .body(new PactDslJsonBody().stringValue("type", "PLAYER_NOT_FOUND"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "ratedMember")
    void readsMembershipAndRating() {
        assertThat(players.find("pact-rated")).contains(new Entrant("pact-rated", 1840, true));
    }

    @Test
    @PactTestFor(pactMethod = "unknownPlayer")
    void anUnknownPlayerIsNoEntrant() {
        assertThat(players.find("pact-nobody")).isEmpty();
    }
}
