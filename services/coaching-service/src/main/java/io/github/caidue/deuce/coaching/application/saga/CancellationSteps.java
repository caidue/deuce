package io.github.caidue.deuce.coaching.application.saga;

import io.github.caidue.deuce.coaching.domain.PayoutDue;
import java.util.List;
import java.util.UUID;

/**
 * The steps of the cancellation saga (ADR 0021). The pivot, accepting the cancellation, came before the saga started;
 * every step here is retriable: it may be delayed, never refused.
 */
public interface CancellationSteps {

    void cancelCourt(UUID lessonId, UUID bookingId, String reason);

    void refundPlayer(UUID lessonId, UUID bookingId, long refundCents);

    /** Every payout on its own, like the payouts themselves: an unreachable coach does not hold up the club. */
    void reversePayouts(UUID lessonId, List<PayoutDue> payouts);

    void close(UUID lessonId);
}
