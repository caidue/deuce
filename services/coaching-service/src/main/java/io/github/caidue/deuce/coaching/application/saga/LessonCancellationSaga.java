package io.github.caidue.deuce.coaching.application.saga;

/**
 * The cancellation of a settled lesson (ADR 0021), written by hand. Undoing a saga that passed its pivot is not a
 * matter of running its compensations: it is a new business transaction with a pivot of its own. Here the pivot comes
 * first (accept the cancellation: settled, 24 hours ahead), so every step after it is retriable:
 *
 * <pre>
 * accept ══ pivot ══ cancel court ── refund player ── take back coach's payout ┬ close
 *                                                    take back club's payout  ┘
 * </pre>
 *
 * The player gets the money back before coach and club return theirs: the club fronts it, and collects the coach's
 * part whenever the bank reaches them.
 */
public final class LessonCancellationSaga {

    public static final String REASON = "CANCELLED_BY_PLAYER";

    private final CancellationSteps steps;

    public LessonCancellationSaga(CancellationSteps steps) {
        this.steps = steps;
    }

    public LessonOutcome run(CancellationRequest request) {
        steps.cancelCourt(request.lessonId(), request.bookingId(), REASON);
        steps.refundPlayer(request.lessonId(), request.bookingId(), request.refundCents());
        steps.reversePayouts(request.lessonId(), request.payouts());
        steps.close(request.lessonId());
        return new LessonOutcome(request.lessonId(), "REFUNDED", null);
    }
}
