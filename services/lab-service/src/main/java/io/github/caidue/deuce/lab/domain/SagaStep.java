package io.github.caidue.deuce.lab.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A saga step a participant reported (ADR 0011), as the lab stores it. {@code step} is the participant's name for
 * it, e.g. CHARGE_SHARE; the lab does not interpret steps beyond the final ones of booking-service.
 */
public record SagaStep(UUID stepId, UUID sagaId, String sagaType, String service, String step, boolean compensation,
                       boolean rejected, String reason, String playerId, Long amountCents, Instant occurredAt) {

    public SagaStep {
        Objects.requireNonNull(stepId, "stepId");
        Objects.requireNonNull(sagaId, "sagaId");
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }

    /** booking-service ends every doubles saga with a confirmed or a failed booking. */
    public boolean endsTheBooking() {
        return !rejected && ("CONFIRM_BOOKING".equals(step) || "FAIL_BOOKING".equals(step));
    }

    /** After rain (ADR 0013), booking-service settles a confirmed booking again: moved indoors or cancelled. */
    public boolean endsTheRain() {
        return !rejected && ("MOVE_INDOORS".equals(step) || "CANCEL_BOOKING".equals(step));
    }

    public boolean rainedOut() {
        return "RAIN_OUT".equals(step);
    }
}
