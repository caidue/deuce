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
        return !lesson() && !rejected && ("CONFIRM_BOOKING".equals(step) || "FAIL_BOOKING".equals(step));
    }

    /** A step of the lesson saga (ADR 0018), reported by coaching-service. */
    public boolean lesson() {
        return "lesson".equals(sagaType);
    }

    /** Where the client gets its answer: a doubles booking's final step, or a lesson's pivot or failure. */
    public boolean answersTheClient() {
        return lesson() ? passesThePivot() || endsTheLesson() : endsTheBooking();
    }

    /** After rain (ADR 0013), booking-service settles a confirmed booking again: moved indoors or cancelled. */
    public boolean endsTheRain() {
        return !rejected && ("MOVE_INDOORS".equals(step) || "CANCEL_BOOKING".equals(step));
    }

    /** coaching-service ends every lesson saga with SETTLE_LESSON, or with RELEASE_COACH before the pivot (ADR 0018). */
    public boolean endsTheLesson() {
        return !rejected && ("SETTLE_LESSON".equals(step) || "RELEASE_COACH".equals(step));
    }

    /** The cancellation saga's pivot (ADR 0021): the player cancelled in time. */
    public boolean cancelsTheLesson() {
        return !rejected && "CANCEL_LESSON".equals(step);
    }

    /** A cancelled lesson ends when all money went back. */
    public boolean closesTheLesson() {
        return !rejected && "CLOSE_LESSON".equals(step);
    }

    /** The lesson's pivot: the player paid. */
    public boolean passesThePivot() {
        return !rejected && "CHARGE_LESSON".equals(step);
    }

    public boolean rainedOut() {
        return "RAIN_OUT".equals(step);
    }
}
