package io.github.caidue.deuce.tournament.adapter;

import static io.restassured.RestAssured.given;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of the consumer-driven contracts (ADR 0008): replays contracts/pacts/*-tournament-service.json (the
 * lab's tournament run, ADR 0019) against the running service. Each state announces its own cup and hands its id over.
 */
@QuarkusTest
@Provider("tournament-service")
@PactFolder("../../contracts/pacts")
class TournamentServicePactVerificationTest {

    @Inject
    FakePlayers players;

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", RestAssured.port));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @State("a cup is open and lab-pact-entrant is a member rated 1500")
    Map<String, Object> openCup() {
        players.member("lab-pact-entrant", 1500);
        return Map.of("tournamentId", announce());
    }

    @State("lab-pact-entrant has entered a cup")
    Map<String, Object> entered() {
        players.member("lab-pact-entrant", 1500);
        String cup = announce();
        given().contentType(ContentType.JSON).body(Map.of("playerId", "lab-pact-entrant"))
                .post("/tournaments/" + cup + "/entries").then().statusCode(200);
        return Map.of("tournamentId", cup);
    }

    private static String announce() {
        Instant close = Instant.now().plus(Duration.ofDays(10));
        return given().contentType(ContentType.JSON)
                .body(Map.of("name", "Club Cup LAB", "startsAt", close.plus(Duration.ofDays(3)).toString(), "drawSize", 8,
                        "entriesCloseAt", close.toString()))
                .post("/tournaments").then().statusCode(200).extract().path("id");
    }
}
