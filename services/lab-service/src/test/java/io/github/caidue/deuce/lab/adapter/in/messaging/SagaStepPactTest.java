package io.github.caidue.deuce.lab.adapter.in.messaging;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven message contract (ADR 0008, ADR 0011): the saga step lab-service reads from every participant
 * through libs/saga-telemetry, fed through the real consumer. Writes
 * contracts/pacts/lab-service-saga-telemetry.json, which the library verifies.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "saga-telemetry", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class SagaStepPactTest {

    private static final String INSTANT = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";
    private static final String SAGA = "a7b8c9d0-0000-4000-8000-000000000001";
    private static final String LESSON = "a7b8c9d0-0000-4000-8000-000000000002";

    @Inject
    SagaStepConsumer consumer;

    @Pact(consumer = "lab-service")
    MessagePact rejectedCharge(MessagePactBuilder builder) {
        return builder.expectsToReceive("a rejected CHARGE_SHARE step")
                .withContent(new PactDslJsonBody().uuid("stepId", "a7b8c9d0-0000-4000-8000-0000000000aa")
                        .uuid("sagaId", SAGA).stringType("sagaType", "epic").stringType("service", "payment-service")
                        .stringValue("step", "CHARGE_SHARE").booleanValue("compensation", false)
                        .stringValue("outcome", "REJECTED").stringType("reason", "DECLINED")
                        .stringType("playerId", "carla").integerType("amountCents", 600L)
                        .stringMatcher("occurredAt", INSTANT, "2026-11-27T10:00:00.123Z"))
                .toPact();
    }

    @Pact(consumer = "lab-service")
    MessagePact lessonPayout(MessagePactBuilder builder) {
        return builder.expectsToReceive("a PAY_OUT step of a lesson")
                .withContent(new PactDslJsonBody().uuid("stepId", "a7b8c9d0-0000-4000-8000-0000000000bb")
                        .uuid("sagaId", LESSON).stringValue("sagaType", "lesson").stringType("service", "coaching-service")
                        .stringValue("step", "PAY_OUT").booleanValue("compensation", false)
                        .stringValue("outcome", "DONE").stringValue("playerId", "coach:mila")
                        .integerType("amountCents", 4500L)
                        .stringMatcher("occurredAt", INSTANT, "2026-11-27T10:00:01.123Z"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "lessonPayout")
    void storesAStepOfASagaV1DidNotKnow(List<Message> messages) {
        consumer.on(messages.getFirst().contentsAsString());

        given().get("/lab/sagas/" + LESSON + "/steps").then().statusCode(200)
                .body("[0].step", equalTo("PAY_OUT")).body("[0].sagaType", equalTo("lesson"))
                .body("[0].playerId", equalTo("coach:mila")).body("[0].amountCents", equalTo(4500));
    }

    @Test
    @PactTestFor(pactMethod = "rejectedCharge")
    void storesTheStep(List<Message> messages) {
        consumer.on(messages.getFirst().contentsAsString());

        given().get("/lab/sagas/" + SAGA + "/steps").then().statusCode(200)
                .body("[0].step", equalTo("CHARGE_SHARE")).body("[0].rejected", equalTo(true))
                .body("[0].playerId", equalTo("carla"));
    }
}
