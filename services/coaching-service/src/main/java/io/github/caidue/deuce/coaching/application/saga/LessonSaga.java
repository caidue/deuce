package io.github.caidue.deuce.coaching.application.saga;

import java.util.UUID;

/**
 * The lesson saga (ADR 0018), written by hand: compensatable steps, one pivot, then retriable steps. The coach's hour
 * is reserved before the saga starts.
 *
 * <pre>
 * 1 hold court ── 2 confirm court ── 3 charge player ══ pivot ══ 4 booked ── 5 pay coach ┬ 6 settled
 *       │                │                  │                                    pay club  ┘
 *       │                │                  │                  (each retried until done, never undone)
 *       ▼                ▼                  ▼
 *  fail lesson ◄─ cancel court ◄──── cancel court
 * </pre>
 *
 * The court is confirmed before the player is charged: a confirmation can still fail (the hold ran out), a charge
 * is the last step that may say no. So once the money is taken, every remaining step can only be delayed, never
 * refused, and the saga needs no refund. Plain, deterministic Java, so Temporal can replay it and tests can run it
 * with fake steps.
 */
public final class LessonSaga {

    private final LessonSteps steps;

    public LessonSaga(LessonSteps steps) {
        this.steps = steps;
    }

    public LessonOutcome run(LessonRequest request) {
        UUID lesson = request.lessonId();

        CourtHold hold = steps.holdCourt(request);
        if (!hold.held()) {
            steps.failLesson(lesson, hold.rejection());
            return failed(lesson, hold.rejection());
        }

        StepResult confirmed = steps.confirmCourt(lesson, hold.bookingId());
        if (!confirmed.succeeded()) {
            return undo(lesson, hold.bookingId(), confirmed.reason());
        }

        StepResult charged = steps.chargePlayer(request, hold.bookingId());
        if (!charged.succeeded()) {
            return undo(lesson, hold.bookingId(), charged.reason());
        }

        steps.markBooked(lesson);
        steps.payOut(lesson, request.payouts());
        steps.markSettled(lesson);
        return new LessonOutcome(lesson, "SETTLED", null);
    }

    private LessonOutcome undo(UUID lesson, UUID booking, String reason) {
        steps.cancelCourt(lesson, booking, reason);
        steps.failLesson(lesson, reason);
        return failed(lesson, reason);
    }

    private static LessonOutcome failed(UUID lesson, String reason) {
        return new LessonOutcome(lesson, "FAILED", reason);
    }
}
