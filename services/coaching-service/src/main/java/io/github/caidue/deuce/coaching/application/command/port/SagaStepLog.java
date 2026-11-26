package io.github.caidue.deuce.coaching.application.command.port;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Saga telemetry (ADR 0011, ADR 0019): the lesson saga's steps. booking-service's singles API and payment-service do
 * not know the lesson, so coaching-service, which orchestrates it, reports every step itself, once it is done. The
 * adapter sends a step after the transaction commits, or at once outside one; it may be lost and no service acts on it.
 */
public interface SagaStepLog {

    String SAGA_TYPE = "lesson";

    enum Step {
        RESERVE_COACH,
        HOLD_SLOT,
        CONFIRM_BOOKING,
        CHARGE_LESSON,
        PAY_OUT,
        SETTLE_LESSON,
        CANCEL_BOOKING,
        RELEASE_COACH,
        // The cancellation saga (ADR 0021)
        CANCEL_LESSON,
        REFUND_LESSON,
        REVERSE_PAYOUT,
        CLOSE_LESSON
    }

    void record(Report report);

    /** One step of the lesson {@code lessonId}. {@code reason} says why it was rejected, or why a compensation ran. */
    record Report(UUID lessonId, Step step, boolean rejected, String reason, String playerId, Long amountCents,
                  Instant at) {

        public Report {
            Objects.requireNonNull(lessonId, "lessonId");
            Objects.requireNonNull(step, "step");
            Objects.requireNonNull(at, "at");
        }

        public static Report done(UUID lessonId, Step step, Instant at) {
            return new Report(lessonId, step, false, null, null, null, at);
        }

        public Report rejected(String why) {
            return new Report(lessonId, step, true, why, playerId, amountCents, at);
        }

        public Report because(String why) {
            return new Report(lessonId, step, rejected, why, playerId, amountCents, at);
        }

        public Report player(String id, Long cents) {
            return new Report(lessonId, step, rejected, reason, id, cents, at);
        }
    }
}
