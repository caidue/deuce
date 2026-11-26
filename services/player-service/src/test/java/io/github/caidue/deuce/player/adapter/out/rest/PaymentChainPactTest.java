package io.github.caidue.deuce.player.adapter.out.rest;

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
import io.github.caidue.deuce.player.application.command.port.PaymentChain.Share;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008): player-service hands the chain on to payment-service and relies on a 200 with
 * CONFIRMED, or FAILED and the reason. Writes contracts/pacts/player-service-payment-service.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "payment-service", port = "9103", pactVersion = PactSpecVersion.V3)
class PaymentChainPactTest {

    private static final UUID PAID = UUID.fromString("d2b2c3d4-0000-4000-8000-000000000001");
    private static final UUID DECLINED = UUID.fromString("d2b2c3d4-0000-4000-8000-000000000002");

    @Inject
    RestPaymentChain payments;

    private static PactDslJsonBody request(UUID id, List<String> players) {
        PactDslJsonBody body = new PactDslJsonBody().uuid("bookingId", id).stringValue("sagaType", "phone-tag");
        PactDslJsonArray shares = body.array("shares");
        players.forEach(p -> shares.object().stringValue("playerId", p).integerType("amountCents", 600).closeObject());
        return (PactDslJsonBody) shares.closeArray();
    }

    @Pact(consumer = "player-service")
    RequestResponsePact paid(PactDslWithProvider builder) {
        return builder
                .given("the payment provider accepts every charge")
                .uponReceiving("the payment link of a chain")
                .method("POST").path("/doubles-booking-chain")
                .headers(Map.of("Content-Type", "application/json"))
                .body(request(PAID, List.of("ana", "ben")))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("bookingId", PAID).stringValue("status", "CONFIRMED"))
                .toPact();
    }

    @Pact(consumer = "player-service")
    RequestResponsePact declined(PactDslWithProvider builder) {
        return builder
                .given("the payment provider declines player broke")
                .uponReceiving("the payment link of a chain with a declined share")
                .method("POST").path("/doubles-booking-chain")
                .headers(Map.of("Content-Type", "application/json"))
                .body(request(DECLINED, List.of("ana", "broke")))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("bookingId", DECLINED).stringValue("status", "FAILED")
                        .stringValue("failureReason", "PAYMENT_DECLINED"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "paid")
    void theRestOfTheChainConfirms() {
        assertThat(payments.continueChain(PAID, "phone-tag", List.of(new Share("ana", 600), new Share("ben", 600)))
                .status()).isEqualTo("CONFIRMED");
    }

    @Test
    @PactTestFor(pactMethod = "declined")
    void aDeclineComesBackAsTheReason() {
        assertThat(payments.continueChain(DECLINED, "phone-tag", List.of(new Share("ana", 600), new Share("broke", 600)))
                .failureReason()).contains("PAYMENT_DECLINED");
    }
}
