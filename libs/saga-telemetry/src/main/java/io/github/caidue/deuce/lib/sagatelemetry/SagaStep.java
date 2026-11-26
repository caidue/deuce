package io.github.caidue.deuce.lib.sagatelemetry;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * One saga step a participant performed for the first time (ADR 0011). Build it with {@link #of} and the
 * {@code with…} methods, then hand it to {@link SagaTelemetry#record}.
 */
public record SagaStep(UUID sagaId, String sagaType, Step step, Outcome outcome, String reason, String playerId,
                       Long amountCents, Instant occurredAt) {

    public enum Step {
        HOLD_SLOT(false),
        RESERVE_QUOTA(false),
        CHARGE_SHARE(false),
        CONFIRM_BOOKING(false),
        FAIL_BOOKING(true),
        RELEASE_QUOTA(true),
        REFUND_SHARE(true),
        /** Rain hit the confirmed booking; it waits for an indoor court (ADR 0013). */
        RAIN_OUT(false),
        MOVE_INDOORS(false),
        /** Undoes a confirmed booking after rain, or the court of a failed lesson (ADR 0018). */
        CANCEL_BOOKING(true),
        /** Lessons (ADR 0018), reported by coaching-service, which orchestrates them: the coach's hour is taken. */
        RESERVE_COACH(false),
        /** The pivot of the lesson saga: the player paid. */
        CHARGE_LESSON(false),
        /** One part of the lesson's price paid out (playerId = the payee); retried until it is. */
        PAY_OUT(false),
        /** Coach and club are paid. */
        SETTLE_LESSON(false),
        /** The lesson failed before the pivot; the coach's hour is free again. */
        RELEASE_COACH(true),
        /** The pivot of a lesson's cancellation (ADR 0021): the player cancelled in time. */
        CANCEL_LESSON(false),
        /** The player gets the lesson's price back. */
        REFUND_LESSON(true),
        /** A payout taken back from its payee (playerId = the payee). */
        REVERSE_PAYOUT(true),
        /** All money went back. */
        CLOSE_LESSON(false);

        private final boolean compensation;

        Step(boolean compensation) {
            this.compensation = compensation;
        }

        public boolean compensation() {
            return compensation;
        }
    }

    public enum Outcome {
        DONE,
        REJECTED
    }

    public SagaStep {
        Objects.requireNonNull(sagaId, "sagaId");
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }

    /** A step that was done. */
    public static SagaStep of(UUID sagaId, Step step, Instant occurredAt) {
        return new SagaStep(sagaId, null, step, Outcome.DONE, null, null, null, occurredAt);
    }

    public SagaStep rejected(String why) {
        return new SagaStep(sagaId, sagaType, step, Outcome.REJECTED, why, playerId, amountCents, occurredAt);
    }

    /** Why a compensation ran, e.g. PAYMENT_DECLINED. */
    public SagaStep because(String why) {
        return new SagaStep(sagaId, sagaType, step, outcome, why, playerId, amountCents, occurredAt);
    }

    public SagaStep withSagaType(String type) {
        return new SagaStep(sagaId, type, step, outcome, reason, playerId, amountCents, occurredAt);
    }

    public SagaStep forPlayer(String player, Long cents) {
        return new SagaStep(sagaId, sagaType, step, outcome, reason, player, cents, occurredAt);
    }
}
