package io.github.caidue.deuce.orchestrator.adapter.in.temporal;

import io.github.caidue.deuce.orchestrator.application.saga.Hold;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import io.temporal.activity.ActivityInterface;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The saga steps as Temporal activities. Temporal records each result, so a restarted worker never repeats one. */
@ActivityInterface
public interface SagaStepActivities {

    Hold holdSlot(SagaRequest request);

    StepResult reserveQuota(UUID bookingId, List<String> playerIds, Instant slotEndsAt, String sagaType);

    StepResult chargeShare(UUID bookingId, ShareDue share);

    StepResult confirmBooking(UUID bookingId);

    void refundCharges(UUID bookingId);

    void releaseQuota(UUID bookingId);

    void failBooking(UUID bookingId, String reason);
}
