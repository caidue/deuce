package io.github.caidue.deuce.player.adapter;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Consumer;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side for lab-service's HTTP pact (ADR 0008): registering players and reading quota reservations,
 * replayed from contracts/pacts/lab-service-player-service.json against the running service.
 */
@QuarkusTest
@Provider("player-service")
@Consumer("lab-service")
@PactFolder("../../contracts/pacts")
class PlayerServiceHttpPactVerificationTest {

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", RestAssured.port));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @State("booking 7d2c1b0a-9e8f-4a7b-8c6d-5e4f3a2b1c01 holds quota")
    void quotaHeld() {
        QuotaApiTest.reserve(UUID.fromString("7d2c1b0a-9e8f-4a7b-8c6d-5e4f3a2b1c01"), List.of(TestPlayers.register("MEMBER")))
                .statusCode(200);
    }
}
