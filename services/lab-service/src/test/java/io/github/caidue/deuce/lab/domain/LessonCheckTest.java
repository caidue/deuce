package io.github.caidue.deuce.lab.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LessonCheckTest {

    private static final UUID LESSON = UUID.randomUUID();
    private static final Instant T = Instant.parse("2030-06-01T10:00:00Z");

    @Test
    void aSettledLessonPaysOutWhatWasCharged() {
        assertThat(LessonCheck.moneyAddsUp("SETTLED", 6000, 6000, 6000).holds()).isTrue();
        assertThat(LessonCheck.moneyAddsUp("SETTLED", 6000, 6000, 1500).holds()).isFalse();
        assertThat(LessonCheck.moneyAddsUp("FAILED", 6000, 0, 0).holds()).isTrue();
        assertThat(LessonCheck.moneyAddsUp("FAILED", 6000, 6000, 0).holds()).as("charged but failed").isFalse();
    }

    @Test
    void aCompensationAfterTheChargeBreaksThePivot() {
        List<SagaStep> forward = List.of(step("HOLD_SLOT", false, 0), step("CHARGE_LESSON", false, 1),
                step("PAY_OUT", false, 2));
        List<SagaStep> undone = List.of(step("HOLD_SLOT", false, 0), step("CHARGE_LESSON", false, 1),
                step("CANCEL_BOOKING", true, 2));
        List<SagaStep> declined = List.of(step("HOLD_SLOT", false, 0), rejected("CHARGE_LESSON", 1),
                step("CANCEL_BOOKING", true, 2));

        assertThat(LessonCheck.nothingUndoneAfterThePivot(forward).holds()).isTrue();
        assertThat(LessonCheck.nothingUndoneAfterThePivot(undone).holds()).isFalse();
        assertThat(LessonCheck.nothingUndoneAfterThePivot(declined).holds()).as("a declined charge is no pivot").isTrue();
    }

    @Test
    void aCancellationMayUndoWhatTheBookingDid() {
        List<SagaStep> cancelled = List.of(step("CHARGE_LESSON", false, 1), step("SETTLE_LESSON", false, 2),
                step("CANCEL_LESSON", false, 3), step("REFUND_LESSON", true, 4), step("REVERSE_PAYOUT", true, 5));

        assertThat(LessonCheck.nothingUndoneAfterThePivot(cancelled).holds()).isTrue();
        assertThat(LessonCheck.moneyAddsUp("REFUNDED", 6000, 0, 0).holds()).isTrue();
        assertThat(LessonCheck.moneyAddsUp("REFUNDED", 6000, 0, 4500).holds()).isFalse();
    }

    @Test
    void theClubIsPaidBeforeAnUnreachableCoach() {
        List<SagaStep> steps = List.of(payout("club", 1), payout("coach:mila", 7));

        assertThat(LessonCheck.clubNotHeldUp(steps, "coach:mila").holds()).isTrue();
        assertThat(LessonCheck.clubNotHeldUp(List.of(payout("coach:mila", 1), payout("club", 7)), "coach:mila").holds())
                .isFalse();
    }

    @Test
    void theCourtFollowsTheLesson() {
        assertThat(LessonCheck.courtMatches("SETTLED", "BOOKED").holds()).isTrue();
        assertThat(LessonCheck.courtMatches("FAILED", "BOOKED").holds()).isFalse();
    }

    private static SagaStep step(String name, boolean compensation, int second) {
        return new SagaStep(UUID.randomUUID(), LESSON, "lesson", "coaching-service", name, compensation, false, null, null,
                null, T.plusSeconds(second));
    }

    private static SagaStep rejected(String name, int second) {
        return new SagaStep(UUID.randomUUID(), LESSON, "lesson", "coaching-service", name, false, true,
                "PAYMENT_DECLINED", null, null, T.plusSeconds(second));
    }

    private static SagaStep payout(String payee, int second) {
        return new SagaStep(UUID.randomUUID(), LESSON, "lesson", "coaching-service", "PAY_OUT", false, false, null, payee,
                1500L, T.plusSeconds(second));
    }

    @Test
    void aLessonIsMeasuredToItsPivotAndThePayoutsAfterIt() {
        List<SagaStep> steps = List.of(step("RESERVE_COACH", false, 0), step("CONFIRM_BOOKING", false, 1),
                step("CHARGE_LESSON", false, 2), payout("club", 3), payout("coach:mila", 9), step("SETTLE_LESSON", false, 9));

        RunMetrics metrics = RunMetrics.of(T, T.plusSeconds(10), T.plusSeconds(11), steps);

        assertThat(metrics.latencyMillis()).isEqualTo(2000);
        assertThat(metrics.inconsistencyWindowMillis()).isEqualTo(7000);
    }
}
