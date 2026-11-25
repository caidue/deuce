package io.github.caidue.deuce.orchestrator.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008): what saga-orchestrator needs from payment-service, exercised through the
 * real adapter and its generated REST client. The OpenAPI file fixes paths and fields; this pact pins the
 * behaviour the saga relies on: a capture answers 200, a decline answers 402 with type PAYMENT_DECLINED (a
 * business answer the saga compensates, not an error it retries), and a refund always succeeds.
 * Writes contracts/pacts/saga-orchestrator-payment-service.json, which payment-service verifies.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "payment-service", port = "9103", pactVersion = PactSpecVersion.V3)
class PaymentParticipantPactTest {

    /** What the generated REST client sends: application/json without a charset. */
    private static final String JSON = "application/json";
    // Fixed examples, so a regenerated pact file only changes when the contract does.
    private static final UUID BOOKING = UUID.fromString("6f1c9f3e-2b4a-4c55-9d9e-0b7e3b1f4a10");
    private static final UUID CHARGE = UUID.fromString("0d6e2f43-8c1a-4e2b-9a57-3c4f5e6a7b81");

    @Inject
    RestPaymentParticipant payments;

    @Pact(consumer = "saga-orchestrator")
    RequestResponsePact chargeCaptured(PactDslWithProvider builder) {
        return builder
                .given("the payment provider accepts every charge")
                .uponReceiving("a charge for one share")
                .method("POST").path("/charges")
                .headers(Map.of("Idempotency-Key", BOOKING + ":ana", "Content-Type", JSON))
                .body(new PactDslJsonBody()
                        .uuid("bookingId", BOOKING).stringValue("playerId", "ana").integerType("amountCents", 600))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("id", CHARGE).stringValue("status", "CAPTURED"))
                .toPact();
    }

    @Pact(consumer = "saga-orchestrator")
    RequestResponsePact chargeDeclined(PactDslWithProvider builder) {
        return builder
                .given("the payment provider declines player broke")
                .uponReceiving("a charge the provider declines")
                .method("POST").path("/charges")
                .headers(Map.of("Idempotency-Key", BOOKING + ":broke", "Content-Type", JSON))
                .body(new PactDslJsonBody()
                        .uuid("bookingId", BOOKING).stringValue("playerId", "broke").integerType("amountCents", 600))
                .willRespondWith().status(402)
                .headers(Map.of("Content-Type", "application/problem+json"))
                .body(new PactDslJsonBody().stringValue("type", "PAYMENT_DECLINED"))
                .toPact();
    }

    @Pact(consumer = "saga-orchestrator")
    RequestResponsePact refund(PactDslWithProvider builder) {
        return builder
                .uponReceiving("a refund of every charge of a booking")
                .method("POST").path("/refunds")
                .headers(Map.of("Content-Type", JSON))
                .body(new PactDslJsonBody().uuid("bookingId", BOOKING))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("bookingId", BOOKING).integerType("refundedCharges", 0))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "chargeCaptured")
    void aCapturedShareIsAStepThatSucceeded() {
        assertThat(payments.charge(BOOKING, new ShareDue("ana", 600), BOOKING + ":ana")).isEqualTo(StepResult.ok());
    }

    @Test
    @PactTestFor(pactMethod = "chargeDeclined")
    void aDeclinedShareIsABusinessAnswerNotAnError() {
        assertThat(payments.charge(BOOKING, new ShareDue("broke", 600), BOOKING + ":broke"))
                .isEqualTo(StepResult.rejected("PAYMENT_DECLINED"));
    }

    @Test
    @PactTestFor(pactMethod = "refund")
    void refundsTheBooking() {
        payments.refundAll(BOOKING);
    }
}
