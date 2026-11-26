package io.github.caidue.deuce.orchestrator.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.caidue.deuce.orchestrator.application.saga.EpicSaga;
import io.github.caidue.deuce.orchestrator.application.saga.EpicSteps;
import io.github.caidue.deuce.orchestrator.application.saga.Hold;
import io.github.caidue.deuce.orchestrator.application.saga.SagaOutcome;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EpicSagaTest {

    private static final List<String> PLAYERS = List.of("ana", "ben", "carla", "dan");
    private static final SagaRequest REQUEST =
            new SagaRequest(UUID.randomUUID(), "epic", "clay-1", Instant.parse("2026-12-24T09:00:00Z"), PLAYERS);

    private static final Instant SLOT_ENDS_AT = Instant.parse("2026-12-24T10:00:00Z");

    /** Records every step; answers can be changed per test. */
    static final class Steps implements EpicSteps {
        final List<String> calls = new ArrayList<>();
        Hold hold = Hold.held(SLOT_ENDS_AT, PLAYERS.stream().map(p -> new ShareDue(p, 600)).toList());
        StepResult quota = StepResult.ok();
        String declinedPlayer;
        StepResult confirmation = StepResult.ok();

        @Override
        public Hold holdSlot(SagaRequest request) {
            calls.add("hold");
            return hold;
        }

        @Override
        public StepResult reserveQuota(UUID bookingId, List<String> playerIds, Instant slotEndsAt, String sagaType) {
            calls.add(slotEndsAt.equals(SLOT_ENDS_AT) ? "reserve quota" : "reserve quota until " + slotEndsAt);
            return quota;
        }

        @Override
        public StepResult chargeShare(UUID bookingId, ShareDue share) {
            calls.add("charge " + share.playerId());
            return share.playerId().equals(declinedPlayer) ? StepResult.rejected("PAYMENT_DECLINED") : StepResult.ok();
        }

        @Override
        public StepResult confirmBooking(UUID bookingId) {
            calls.add("confirm");
            return confirmation;
        }

        @Override
        public void refundCharges(UUID bookingId) {
            calls.add("refund");
        }

        @Override
        public void releaseQuota(UUID bookingId) {
            calls.add("release quota");
        }

        @Override
        public void failBooking(UUID bookingId, String reason) {
            calls.add("fail " + reason);
        }
    }

    @Test
    void allStepsSucceed() {
        Steps steps = new Steps();

        SagaOutcome outcome = new EpicSaga(steps).run(REQUEST);

        assertThat(outcome.status()).isEqualTo("CONFIRMED");
        assertThat(steps.calls).containsExactly("hold", "reserve quota", "charge ana", "charge ben", "charge carla",
                "charge dan", "confirm");
    }

    @Test
    void aRejectedHoldEndsTheSagaWithNothingToUndo() {
        Steps steps = new Steps();
        steps.hold = Hold.rejected("SLOT_HELD");

        assertThat(new EpicSaga(steps).run(REQUEST)).isEqualTo(SagaOutcome.failed(REQUEST.bookingId(), "SLOT_HELD"));
        assertThat(steps.calls).containsExactly("hold");
    }

    @Test
    void rejectedQuotaReleasesTheHold() {
        Steps steps = new Steps();
        steps.quota = StepResult.rejected("NO_MEMBERSHIP");

        assertThat(new EpicSaga(steps).run(REQUEST).failureReason()).isEqualTo("QUOTA_REJECTED");
        assertThat(steps.calls).containsExactly("hold", "reserve quota", "fail QUOTA_REJECTED");
    }

    @Test
    void aDeclinedShareUndoesEverythingInReverse() {
        Steps steps = new Steps();
        steps.declinedPlayer = "carla";

        assertThat(new EpicSaga(steps).run(REQUEST).failureReason()).isEqualTo("PAYMENT_DECLINED");
        assertThat(steps.calls).containsExactly("hold", "reserve quota", "charge ana", "charge ben", "charge carla",
                "refund", "release quota", "fail PAYMENT_DECLINED");
    }

    @Test
    void anExpiredHoldAtConfirmationRefundsAndReleases() {
        Steps steps = new Steps();
        steps.confirmation = StepResult.rejected("HOLD_EXPIRED");

        assertThat(new EpicSaga(steps).run(REQUEST).failureReason()).isEqualTo("HOLD_EXPIRED");
        assertThat(steps.calls).endsWith("confirm", "refund", "release quota", "fail HOLD_EXPIRED");
    }
}
