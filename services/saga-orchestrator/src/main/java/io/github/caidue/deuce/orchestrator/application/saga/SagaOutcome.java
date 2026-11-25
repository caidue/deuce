package io.github.caidue.deuce.orchestrator.application.saga;

import java.util.UUID;

/** status is CONFIRMED or FAILED (with a reason such as QUOTA_REJECTED or PAYMENT_DECLINED). */
public record SagaOutcome(UUID bookingId, String status, String failureReason) {

    public static SagaOutcome confirmed(UUID bookingId) {
        return new SagaOutcome(bookingId, "CONFIRMED", null);
    }

    public static SagaOutcome failed(UUID bookingId, String reason) {
        return new SagaOutcome(bookingId, "FAILED", reason);
    }
}
