package io.github.caidue.deuce.coaching.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.caidue.deuce.coaching.application.saga.CourtHold;
import io.github.caidue.deuce.coaching.application.saga.LessonOutcome;
import io.github.caidue.deuce.coaching.application.saga.LessonRequest;
import io.github.caidue.deuce.coaching.application.saga.LessonSaga;
import io.github.caidue.deuce.coaching.application.saga.LessonSteps;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import io.github.caidue.deuce.coaching.domain.PayoutDue;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LessonSagaTest {

    private static final UUID LESSON = UUID.randomUUID();
    private static final UUID BOOKING = UUID.randomUUID();
    private static final LessonRequest REQUEST = new LessonRequest(LESSON, "ana", "clay-1",
            Instant.parse("2030-06-01T08:00:00Z"), 6000,
            List.of(new PayoutDue("coach:mila", 4500), new PayoutDue("club", 1500)));

    private final Steps steps = new Steps();

    @Test
    void afterThePivotTheCoachAndTheClubArePaid() {
        LessonOutcome outcome = new LessonSaga(steps).run(REQUEST);

        assertThat(outcome.status()).isEqualTo("SETTLED");
        assertThat(steps.calls).containsExactly("hold", "confirm", "charge", "booked", "pay coach:mila 4500",
                "pay club 1500", "settled");
    }

    @Test
    void aTakenCourtFailsTheLessonAndFreesTheCoach() {
        steps.hold = CourtHold.rejected("SLOT_BOOKED");

        LessonOutcome outcome = new LessonSaga(steps).run(REQUEST);

        assertThat(outcome).isEqualTo(new LessonOutcome(LESSON, "FAILED", "SLOT_BOOKED"));
        assertThat(steps.calls).containsExactly("hold", "fail SLOT_BOOKED");
    }

    @Test
    void aHoldThatRanOutIsGivenBackBeforeAnyMoneyMoves() {
        steps.confirm = StepResult.no("HOLD_EXPIRED");

        assertThat(new LessonSaga(steps).run(REQUEST).failureReason()).isEqualTo("HOLD_EXPIRED");
        assertThat(steps.calls).containsExactly("hold", "confirm", "cancel", "fail HOLD_EXPIRED");
    }

    @Test
    void aDeclinedChargeCancelsTheConfirmedCourtAndNeedsNoRefund() {
        steps.charge = StepResult.no("PAYMENT_DECLINED");

        assertThat(new LessonSaga(steps).run(REQUEST).failureReason()).isEqualTo("PAYMENT_DECLINED");
        assertThat(steps.calls).containsExactly("hold", "confirm", "charge", "cancel", "fail PAYMENT_DECLINED");
    }

    private static final class Steps implements LessonSteps {

        final List<String> calls = new ArrayList<>();
        CourtHold hold = CourtHold.held(BOOKING);
        StepResult confirm = StepResult.ok();
        StepResult charge = StepResult.ok();

        @Override
        public CourtHold holdCourt(LessonRequest request) {
            calls.add("hold");
            return hold;
        }

        @Override
        public StepResult confirmCourt(UUID lessonId, UUID bookingId) {
            calls.add("confirm");
            return confirm;
        }

        @Override
        public StepResult chargePlayer(LessonRequest request, UUID bookingId) {
            calls.add("charge");
            return charge;
        }

        @Override
        public void markBooked(UUID lessonId) {
            calls.add("booked");
        }

        @Override
        public void payOut(UUID lessonId, List<PayoutDue> payouts) {
            payouts.forEach(payout -> calls.add("pay " + payout.payee() + " " + payout.amountCents()));
        }

        @Override
        public void markSettled(UUID lessonId) {
            calls.add("settled");
        }

        @Override
        public void cancelCourt(UUID lessonId, UUID bookingId, String reason) {
            calls.add("cancel");
        }

        @Override
        public void failLesson(UUID lessonId, String reason) {
            calls.add("fail " + reason);
        }
    }
}
