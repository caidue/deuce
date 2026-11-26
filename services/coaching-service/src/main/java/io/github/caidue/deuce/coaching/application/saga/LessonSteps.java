package io.github.caidue.deuce.coaching.application.saga;

import io.github.caidue.deuce.coaching.domain.PayoutDue;
import java.util.List;
import java.util.UUID;

/**
 * The steps of the lesson saga, one call per participant action. Each is a Temporal activity and idempotent, because
 * Temporal retries a step that fails technically.
 */
public interface LessonSteps {

    // Compensatable: undone if a later step before the pivot says no.
    CourtHold holdCourt(LessonRequest request);

    StepResult confirmCourt(UUID lessonId, UUID bookingId);

    // The pivot: once the player has paid, the lesson goes ahead.
    StepResult chargePlayer(LessonRequest request, UUID bookingId);

    // Retriable: after the pivot nothing may fail for business reasons; technical failures are retried until done.
    void markBooked(UUID lessonId);

    /** Every payout on its own: one payee that cannot be reached does not hold up the others. Returns when all are paid. */
    void payOut(UUID lessonId, List<PayoutDue> payouts);

    void markSettled(UUID lessonId);

    // Compensations.
    void cancelCourt(UUID lessonId, UUID bookingId, String reason);

    void failLesson(UUID lessonId, String reason);
}
