package io.github.caidue.deuce.coaching.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008, ADR 0018): the lesson's charge (the pivot) and its payouts. Writes
 * contracts/pacts/coaching-service-payment-service.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "payment-service", port = "9103", pactVersion = PactSpecVersion.V3)
class PaymentsPactTest {

    private static final UUID LESSON = UUID.fromString("4c5d6e7f-8091-4a2b-9c3d-4e5f60718293");
    private static final UUID BOOKING = UUID.fromString("5d6e7f80-91a2-4b3c-8d4e-5f6071829304");

    @Inject
    RestPaymentDesk payments;

    private static PactDslJsonBody charge(String player) {
        return new PactDslJsonBody().uuid("bookingId", BOOKING).stringValue("playerId", player)
                .integerType("amountCents", 6000);
    }

    private static PactDslJsonBody payout(String payee) {
        return new PactDslJsonBody().uuid("reference", LESSON).stringValue("payee", payee).integerType("amountCents", 4500);
    }

    @Pact(consumer = "coaching-service")
    RequestResponsePact chargesTheLesson(PactDslWithProvider builder) {
        return builder
                .given("the payment provider accepts every charge")
                .uponReceiving("the charge of a lesson")
                .method("POST").path("/charges")
                .headers(Map.of("Content-Type", "application/json", "Idempotency-Key", "lesson:" + LESSON))
                .body(charge("pact-learner"))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("id").stringValue("status", "CAPTURED"))
                .toPact();
    }

    @Pact(consumer = "coaching-service")
    RequestResponsePact declinesTheLesson(PactDslWithProvider builder) {
        return builder
                .given("the payment provider declines player broke")
                .uponReceiving("the charge of a lesson for a player the provider declines")
                .method("POST").path("/charges")
                .headers(Map.of("Content-Type", "application/json", "Idempotency-Key", "lesson:" + LESSON + ":broke"))
                .body(charge("broke"))
                .willRespondWith().status(402).headers(Map.of("Content-Type", "application/problem+json"))
                .body(new PactDslJsonBody().stringValue("type", "PAYMENT_DECLINED"))
                .toPact();
    }

    @Pact(consumer = "coaching-service")
    RequestResponsePact paysTheCoach(PactDslWithProvider builder) {
        return builder
                .given("the payment provider accepts every charge")
                .uponReceiving("a payout of a lesson to the coach")
                .method("POST").path("/payouts")
                .headers(Map.of("Content-Type", "application/json", "Idempotency-Key", "lesson:" + LESSON + ":coach:mila"))
                .body(payout("coach:mila"))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("id").stringValue("status", "PAID"))
                .toPact();
    }

    @Pact(consumer = "coaching-service")
    RequestResponsePact payeeUnreachable(PactDslWithProvider builder) {
        return builder
                .given("the payment provider cannot reach coach:away")
                .uponReceiving("a payout to a payee the provider cannot reach")
                .method("POST").path("/payouts")
                .headers(Map.of("Content-Type", "application/json", "Idempotency-Key", "lesson:" + LESSON + ":coach:away"))
                .body(payout("coach:away"))
                .willRespondWith().status(503).headers(Map.of("Content-Type", "application/problem+json"))
                .body(new PactDslJsonBody().stringValue("type", "PAYEE_UNREACHABLE"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "chargesTheLesson")
    void chargesTheLesson() {
        assertThat(payments.charge("lesson:" + LESSON, BOOKING, "pact-learner", 6000)).isEqualTo(StepResult.ok());
    }

    @Test
    @PactTestFor(pactMethod = "declinesTheLesson")
    void aDeclineIsABusinessAnswer() {
        assertThat(payments.charge("lesson:" + LESSON + ":broke", BOOKING, "broke", 6000))
                .isEqualTo(StepResult.no("PAYMENT_DECLINED"));
    }

    @Test
    @PactTestFor(pactMethod = "paysTheCoach")
    void paysTheCoach() {
        payments.payOut("lesson:" + LESSON + ":coach:mila", LESSON, "coach:mila", 4500);
    }

    @Test
    @PactTestFor(pactMethod = "payeeUnreachable")
    void anUnreachablePayeeIsAFailureToRetry() {
        assertThatThrownBy(() -> payments.payOut("lesson:" + LESSON + ":coach:away", LESSON, "coach:away", 4500))
                .isInstanceOf(WebApplicationException.class);
    }
}
