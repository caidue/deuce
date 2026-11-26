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
 * Provider side for booking-service's HTTP pact (ADR 0008): the sync choreography's first link (ADR 0012), replayed
 * from contracts/pacts/booking-service-player-service.json. payment-service is faked by FakePaymentChain.
 */
@QuarkusTest
@Provider("player-service")
@Consumer("booking-service")
@PactFolder("../../contracts/pacts")
class PlayerServiceChainPactVerificationTest {

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", RestAssured.port));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @State("players pact-ana, pact-ben, pact-carla and pact-dan are members")
    void fourMembers() {
        register("pact-ana", "MEMBER");
        register("pact-ben", "MEMBER");
        register("pact-carla", "MEMBER");
        register("pact-dan", "MEMBER");
    }

    @State("players pact-ana, pact-ben, pact-carla are members and pact-gus has no membership")
    void threeMembersAndGus() {
        register("pact-ana", "MEMBER");
        register("pact-ben", "MEMBER");
        register("pact-carla", "MEMBER");
        register("pact-gus", "NONE");
    }

    private static void register(String id, String membership) {
        given().contentType(ContentType.JSON).body(Map.of("name", id, "membership", membership))
                .put("/players/" + id).then().statusCode(204);
    }
}
