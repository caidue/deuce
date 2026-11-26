package io.github.caidue.deuce.orchestrator.adapter.in.temporal;

import io.github.caidue.deuce.orchestrator.application.saga.EpicSaga;
import io.github.caidue.deuce.orchestrator.application.saga.EpicSteps;
import io.github.caidue.deuce.orchestrator.application.saga.Hold;
import io.github.caidue.deuce.orchestrator.application.saga.SagaOutcome;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import io.quarkiverse.temporal.TemporalActivityStub;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Runs {@link EpicSaga} durably: every step is an activity, so if the orchestrator crashes mid-saga, Temporal
 * replays the recorded steps and continues with the next one. Technical failures of a step (participant down,
 * 5xx) are retried with backoff until the participant answers; business answers (declined, rejected) are not.
 */
public class EpicSagaWorkflowImpl implements EpicSagaWorkflow {

    @TemporalActivityStub(startToCloseTimeout = "10s", retryInitialInterval = "1s", retryMaximumInterval = "10s")
    SagaStepActivities activities;

    @Override
    public SagaOutcome run(SagaRequest request) {
        return new EpicSaga(new ActivitySteps()).run(request);
    }

    /** The saga's steps, each one a call to an activity. */
    private final class ActivitySteps implements EpicSteps {

        @Override
        public Hold holdSlot(SagaRequest request) {
            return activities.holdSlot(request);
        }

        @Override
        public StepResult reserveQuota(UUID bookingId, List<String> playerIds, Instant slotEndsAt, String sagaType) {
            return activities.reserveQuota(bookingId, playerIds, slotEndsAt, sagaType);
        }

        @Override
        public StepResult chargeShare(UUID bookingId, ShareDue share) {
            return activities.chargeShare(bookingId, share);
        }

        @Override
        public StepResult confirmBooking(UUID bookingId) {
            return activities.confirmBooking(bookingId);
        }

        @Override
        public void refundCharges(UUID bookingId) {
            activities.refundCharges(bookingId);
        }

        @Override
        public void releaseQuota(UUID bookingId) {
            activities.releaseQuota(bookingId);
        }

        @Override
        public void failBooking(UUID bookingId, String reason) {
            activities.failBooking(bookingId, reason);
        }
    }
}
