package io.github.caidue.deuce.payment.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonArray;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008): at the end of the chain payment-service asks booking-service to confirm and
 * relies on 200, or on 409 with a problem type it passes back as the reason. Writes
 * contracts/pacts/payment-service-booking-service.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "booking-service", port = "9101", pactVersion = PactSpecVersion.V3)
class BookingChainPactTest {

    private static final UUID HELD = UUID.fromString("e3c3d4e5-0000-4000-8000-000000000001");
    private static final UUID FAILED = UUID.fromString("3c0d9e7b-6a5f-4b21-9c8d-7e6f5a4b3c21");

    @Inject
    RestBookingChain bookings;

    @Pact(consumer = "payment-service")
    RequestResponsePact confirmed(PactDslWithProvider builder) {
        return builder
                .given("doubles booking e3c3d4e5-0000-4000-8000-000000000001 is held")
                .uponReceiving("the confirmation at the end of a chain")
                .method("POST").path("/internal/doubles-bookings/" + HELD + "/confirmation")
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("bookingId", HELD).stringValue("status", "CONFIRMED"))
                .toPact();
    }

    @Pact(consumer = "payment-service")
    RequestResponsePact refused(PactDslWithProvider builder) {
        return builder
                .given("doubles booking 3c0d9e7b-6a5f-4b21-9c8d-7e6f5a4b3c21 failed with PAYMENT_DECLINED")
                .uponReceiving("the confirmation of a booking that already failed")
                .method("POST").path("/internal/doubles-bookings/" + FAILED + "/confirmation")
                .willRespondWith().status(409)
                .headers(Map.of("Content-Type", "application/problem+json"))
                .body(new PactDslJsonBody().stringValue("type", "PAYMENT_DECLINED"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "confirmed")
    void aHeldBookingIsConfirmed() {
        assertThat(bookings.confirm(HELD)).isEmpty();
    }

    @Test
    @PactTestFor(pactMethod = "refused")
    void aRefusalComesBackAsTheReason() {
        assertThat(bookings.confirm(FAILED)).contains("PAYMENT_DECLINED");
    }
}
