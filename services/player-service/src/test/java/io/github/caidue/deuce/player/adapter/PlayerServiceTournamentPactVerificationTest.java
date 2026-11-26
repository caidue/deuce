package io.github.caidue.deuce.player.adapter;

import static io.restassured.RestAssured.given;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Consumer;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side for tournament-service's HTTP pact (ADR 0017): one player's membership and rating, replayed from
 * contracts/pacts/tournament-service-player-service.json against the running service.
 */
@QuarkusTest
@Provider("player-service")
@Consumer("tournament-service")
@PactFolder("../../contracts/pacts")
class PlayerServiceTournamentPactVerificationTest {

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", RestAssured.port));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @State("player pact-rated is a member with rating 1840")
    void ratedMember() {
        given().contentType(ContentType.JSON).body(Map.of("name", "Pact Rated", "membership", "MEMBER", "rating", 1840))
                .put("/players/pact-rated").then().statusCode(204);
    }

    @State("there is no player pact-nobody")
    void noSuchPlayer() {
        // Nobody registers pact-nobody.
    }
}
