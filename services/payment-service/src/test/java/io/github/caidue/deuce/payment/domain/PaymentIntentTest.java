package io.github.caidue.deuce.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentIntentTest {

    private static final List<Share> SHARES = List.of(new Share("a", 600), new Share("b", 600));

    @Test
    void readyOnlyWithSharesAndReservedQuotaInAnyOrder() {
        PaymentIntent sharesFirst = PaymentIntent.open(UUID.randomUUID());
        sharesFirst.sharesRequested("anthology", SHARES);
        assertThat(sharesFirst.readyToCharge()).isFalse();
        sharesFirst.quotaReserved("anthology");
        assertThat(sharesFirst.readyToCharge()).isTrue();

        PaymentIntent quotaFirst = PaymentIntent.open(UUID.randomUUID());
        quotaFirst.quotaReserved("anthology");
        assertThat(quotaFirst.readyToCharge()).isFalse();
        quotaFirst.sharesRequested("anthology", SHARES);
        assertThat(quotaFirst.readyToCharge()).isTrue();
    }

    @Test
    void aCancelledIntentNeverCharges() {
        PaymentIntent intent = PaymentIntent.open(UUID.randomUUID());
        intent.cancel();
        intent.sharesRequested("anthology", SHARES);
        intent.quotaReserved("anthology");

        assertThat(intent.readyToCharge()).isFalse();
    }
}
