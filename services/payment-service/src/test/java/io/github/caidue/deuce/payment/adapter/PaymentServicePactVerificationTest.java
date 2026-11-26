package io.github.caidue.deuce.payment.adapter;

import static io.github.caidue.deuce.payment.adapter.ChargesApiTest.faults;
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
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of the consumer-driven contracts (ADR 0008): replays every interaction that consumers recorded in
 * contracts/pacts/*-payment-service.json against the running service. A consumer that starts relying on
 * something payment-service does not do fails this build.
 */
@QuarkusTest
@Provider("payment-service")
@PactFolder("../../contracts/pacts")
class PaymentServicePactVerificationTest {

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", RestAssured.port));
    }

    @AfterEach
    void noFaults() {
        faults(List.of(), 0);
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @State("the payment provider accepts every charge")
    void acceptsEveryCharge() {
        faults(List.of(), 0);
    }

    @State("booking 9e8d7c6b-5a49-4382-9172-6e5d4c3b2a10 has a captured charge for ana")
    void capturedCharge() {
        faults(List.of(), 0);
        ChargesApiTest.charge(java.util.UUID.fromString("9e8d7c6b-5a49-4382-9172-6e5d4c3b2a10"), "ana",
                "9e8d7c6b-5a49-4382-9172-6e5d4c3b2a10:ana").statusCode(200);
    }

    @State("lesson 6e7f8091-a2b3-4c4d-9e5f-60718293a4b5 was paid out 4500 to coach:mila")
    void lessonPaidOut() {
        // Idempotent per key, so the state can be set up again.
        given().header("Idempotency-Key", "lab-pact:6e7f8091-a2b3-4c4d-9e5f-60718293a4b5:coach:mila")
                .contentType(ContentType.JSON)
                .body(Map.of("reference", "6e7f8091-a2b3-4c4d-9e5f-60718293a4b5", "payee", "coach:mila", "amountCents", 4500))
                .post("/payouts").then().statusCode(200);
    }

    @State("booking 5d6e7f80-91a2-4b3c-8d4e-5f6071829304 has a captured charge for pact-learner")
    void lessonCharged() {
        faults(List.of(), 0);
        ChargesApiTest.charge(java.util.UUID.fromString("5d6e7f80-91a2-4b3c-8d4e-5f6071829304"), "pact-learner",
                "lesson-pact:5d6e7f80-91a2-4b3c-8d4e-5f6071829304").statusCode(200);
    }

    @State("lesson 4c5d6e7f-8091-4a2b-9c3d-4e5f60718293 was paid out 4500 to coach:mila")
    void coachPaidOut() {
        // A fresh payout key per setup: a reversal from an earlier interaction must not leave nothing to take back.
        given().header("Idempotency-Key", "lab-pact:" + java.util.UUID.randomUUID()).contentType(ContentType.JSON)
                .body(Map.of("reference", "4c5d6e7f-8091-4a2b-9c3d-4e5f60718293", "payee", "coach:mila", "amountCents", 4500))
                .post("/payouts").then().statusCode(200);
    }

    @State("the payment provider cannot reach coach:away")
    void cannotReachAway() {
        given().contentType(ContentType.JSON)
                .body(Map.of("declinedPlayers", List.of(), "delayMillis", 0, "unreachablePayees", List.of("coach:away")))
                .put("/psp/faults").then().statusCode(204);
    }

    @State("the payment provider declines player broke")
    void declinesBroke() {
        faults(List.of("broke"), 0);
    }
}
