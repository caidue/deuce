package io.github.caidue.deuce.orchestrator.adapter;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of booking-service's HTTP pact (ADR 0008): starting the orchestrated sagas, replayed from
 * contracts/pacts/booking-service-saga-orchestrator.json against the real workflows (Temporal test server) with the
 * participants in memory ({@link FakeParticipants}).
 */
@QuarkusTest
@Provider("saga-orchestrator")
@PactFolder("../../contracts/pacts")
class SagaOrchestratorHttpPactVerificationTest {

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", RestAssured.port));
    }

    @AfterEach
    void everyoneMayPay() {
        FakeParticipants.DECLINED_PLAYERS.clear();
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @State("the payment provider declines player broke")
    void declinesBroke() {
        FakeParticipants.DECLINED_PLAYERS.add("broke");
    }
}
