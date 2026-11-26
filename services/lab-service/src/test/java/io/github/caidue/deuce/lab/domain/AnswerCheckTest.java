package io.github.caidue.deuce.lab.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AnswerCheckTest {

    private static final UUID SAGA = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-11-26T10:00:00Z");

    private static SagaStep step(String name, boolean compensation, long millis) {
        return new SagaStep(UUID.randomUUID(), SAGA, "horror-story", "x", name, compensation, false, null, null, null,
                T0.plusMillis(millis));
    }

    @Test
    void compensationsAfterAFailureAreHowASagaCleansUp() {
        assertThat(AnswerCheck.of("FAILED", List.of(step("CHARGE_SHARE", false, 100), step("FAIL_BOOKING", true, 200),
                step("REFUND_SHARE", true, 300))).holds()).isTrue();
    }

    @Test
    void aChargeAfterTheBookingFailedContradictsTheAnswer() {
        InvariantCheck check = AnswerCheck.of("FAILED", List.of(step("CHARGE_SHARE", false, 100),
                step("FAIL_BOOKING", true, 5100), step("CHARGE_SHARE", false, 5120), step("REFUND_SHARE", true, 6640)));

        assertThat(check.holds()).isFalse();
        assertThat(check.detail()).isEqualTo("1 step(s) after the booking failed: [CHARGE_SHARE]");
    }

    @Test
    void nothingIsUndoneAfterAConfirmation() {
        assertThat(AnswerCheck.of("CONFIRMED", List.of(step("CONFIRM_BOOKING", false, 100),
                step("RELEASE_QUOTA", true, 200))).holds()).isFalse();
    }

    @Test
    void rainMayUndoAConfirmedBooking() {
        assertThat(AnswerCheck.of("CONFIRMED", List.of(step("CONFIRM_BOOKING", false, 100), step("RAIN_OUT", false, 5000),
                step("CANCEL_BOOKING", true, 9000), step("REFUND_SHARE", true, 9100))).holds()).isTrue();
    }
}
