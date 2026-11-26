package io.github.caidue.deuce.booking.application.command.port;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Saga telemetry (ADR 0011): the saga steps this service performed, reported the first time only. The adapter
 * sends them after the transaction commits; they may be lost and no service acts on them.
 */
public interface SagaStepLog {

    enum Step {
        HOLD_SLOT,
        CONFIRM_BOOKING,
        FAIL_BOOKING,
        RAIN_OUT,
        MOVE_INDOORS,
        CANCEL_BOOKING
    }

    void record(Report report);

    /** One step. {@code reason} says why it was rejected, or why a compensation ran. */
    record Report(UUID sagaId, String sagaType, Step step, boolean rejected, String reason, String playerId,
                  Long amountCents, Instant at) {

        public Report {
            Objects.requireNonNull(sagaId, "sagaId");
            Objects.requireNonNull(step, "step");
            Objects.requireNonNull(at, "at");
        }

        public static Report done(UUID sagaId, Step step, Instant at) {
            return new Report(sagaId, null, step, false, null, null, null, at);
        }

        public Report rejected(String why) {
            return new Report(sagaId, sagaType, step, true, why, playerId, amountCents, at);
        }

        public Report because(String why) {
            return new Report(sagaId, sagaType, step, rejected, why, playerId, amountCents, at);
        }

        public Report sagaType(String type) {
            return new Report(sagaId, type, step, rejected, reason, playerId, amountCents, at);
        }

        public Report player(String id, Long cents) {
            return new Report(sagaId, sagaType, step, rejected, reason, id, cents, at);
        }
    }
}
