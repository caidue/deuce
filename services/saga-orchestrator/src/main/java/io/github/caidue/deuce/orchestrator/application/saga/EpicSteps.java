package io.github.caidue.deuce.orchestrator.application.saga;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The steps and compensations of the doubles booking saga, one call per participant action. In the Epic saga
 * each step is a Temporal activity that calls the participant's REST API. Every step is idempotent, because
 * Temporal retries steps that fail technically.
 */
public interface EpicSteps {

    Hold holdSlot(SagaRequest request);

    StepResult reserveQuota(UUID bookingId, List<String> playerIds, Instant slotEndsAt, String sagaType);

    StepResult chargeShare(UUID bookingId, ShareDue share);

    StepResult confirmBooking(UUID bookingId);

    void refundCharges(UUID bookingId);

    void releaseQuota(UUID bookingId);

    void failBooking(UUID bookingId, String reason);
}
