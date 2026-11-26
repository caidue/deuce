package io.github.caidue.deuce.lab.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonArray;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.github.caidue.deuce.lab.domain.ServiceStates;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008): lab-service sets the simulated provider's faults and reads a booking's
 * charges to check the invariants. Writes contracts/pacts/lab-service-payment-service.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "payment-service", port = "9103", pactVersion = PactSpecVersion.V3)
class PaymentDeskPactTest {

    private static final UUID BOOKING = UUID.fromString("9e8d7c6b-5a49-4382-9172-6e5d4c3b2a10");
    private static final UUID LESSON = UUID.fromString("6e7f8091-a2b3-4c4d-9e5f-60718293a4b5");

    @Inject
    RestPaymentDesk payments;

    @Pact(consumer = "lab-service")
    RequestResponsePact setFaults(PactDslWithProvider builder) {
        PactDslJsonBody body = new PactDslJsonBody();
        body.array("declinedPlayers").stringValue("lab-pact-carla").closeArray();
        body.integerType("delayMillis", 1500);
        return builder
                .uponReceiving("new faults for the simulated provider")
                .method("PUT").path("/psp/faults")
                .headers(Map.of("Content-Type", "application/json"))
                .body(body)
                .willRespondWith().status(204)
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact charges(PactDslWithProvider builder) {
        return builder
                .given("booking 9e8d7c6b-5a49-4382-9172-6e5d4c3b2a10 has a captured charge for ana")
                .uponReceiving("the charges of a booking")
                .method("GET").path("/charges").query("bookingId=" + BOOKING)
                .willRespondWith().status(200)
                .body(PactDslJsonArray.arrayMinLike(1)
                        .stringValue("playerId", "ana").stringValue("status", "CAPTURED").integerType("amountCents", 600)
                        .integerType("refundedCents", 0)
                        .closeObject())
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact unreachablePayee(PactDslWithProvider builder) {
        PactDslJsonBody body = new PactDslJsonBody();
        body.array("declinedPlayers").closeArray();
        body.integerType("delayMillis", 0);
        body.array("unreachablePayees").stringValue("coach:mila").closeArray();
        return builder
                .uponReceiving("a payee the simulated provider cannot reach")
                .method("PUT").path("/psp/faults")
                .headers(Map.of("Content-Type", "application/json"))
                .body(body)
                .willRespondWith().status(204)
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact payouts(PactDslWithProvider builder) {
        return builder
                .given("lesson 6e7f8091-a2b3-4c4d-9e5f-60718293a4b5 was paid out 4500 to coach:mila")
                .uponReceiving("the payouts of a lesson")
                .method("GET").path("/payouts").query("reference=" + LESSON)
                .willRespondWith().status(200)
                .body(PactDslJsonArray.arrayMinLike(1).stringType("payee", "coach:mila").integerType("amountCents", 4500)
                        .stringValue("status", "PAID")
                        .closeObject())
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "unreachablePayee")
    void makesAPayeeUnreachable() {
        payments.setFaults(List.of(), 0, List.of("coach:mila"));
    }

    @Test
    @PactTestFor(pactMethod = "payouts")
    void sumsThePayoutsOfALesson() {
        assertThat(payments.paidOutCents(LESSON)).isEqualTo(4500);
    }

    @Test
    @PactTestFor(pactMethod = "setFaults")
    void setsTheProvidersFaults() {
        payments.setFaults(List.of("lab-pact-carla"), 1500);
    }

    @Test
    @PactTestFor(pactMethod = "charges")
    void readsTheChargesOfABooking() {
        assertThat(payments.charges(BOOKING)).contains(new ServiceStates.Charge("ana", "CAPTURED"));
        assertThat(payments.capturedCents(BOOKING)).isEqualTo(600);
    }
}
