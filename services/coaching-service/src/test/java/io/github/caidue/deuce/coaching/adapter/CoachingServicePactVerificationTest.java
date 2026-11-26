package io.github.caidue.deuce.coaching.adapter;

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
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of the consumer-driven contracts (ADR 0008): replays contracts/pacts/*-coaching-service.json (the
 * lab's lesson runs, ADR 0019) against the running service, with the saga on Temporal and the participants faked.
 */
@QuarkusTest
@Provider("coaching-service")
@PactFolder("../../contracts/pacts")
class CoachingServicePactVerificationTest {

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", RestAssured.port));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @State("coach mila teaches at 2031-05-06T09:00:00Z")
    void milaTeaches() {
        // Booked once; a second setup finds the hour taken already (409), which is just as good.
        book("mila", "pact-other", "indoor-1", "2031-05-06T09:00:00Z");
    }

    @State("a settled lesson")
    Map<String, Object> settledLesson() {
        Instant hour = Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofDays(700 + (long) (Math.random() * 300)));
        String lesson = book("tomas", "pact-" + UUID.randomUUID(), "clay-1", hour.toString()).path("id");
        Awaitility.await().atMost(Duration.ofSeconds(30)).until(() ->
                "SETTLED".equals(given().get("/lessons/" + lesson).then().extract().path("status")));
        return Map.of("lessonId", lesson);
    }

    private static io.restassured.response.Response book(String coach, String player, String court, String startsAt) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("coachId", coach, "playerId", player, "courtId", court, "startsAt", startsAt))
                .post("/lessons");
    }
}
