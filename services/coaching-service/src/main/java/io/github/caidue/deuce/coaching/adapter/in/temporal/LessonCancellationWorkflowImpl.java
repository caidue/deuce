package io.github.caidue.deuce.coaching.adapter.in.temporal;

import io.github.caidue.deuce.coaching.application.saga.CancellationRequest;
import io.github.caidue.deuce.coaching.application.saga.CancellationSteps;
import io.github.caidue.deuce.coaching.application.saga.LessonCancellationSaga;
import io.github.caidue.deuce.coaching.application.saga.LessonOutcome;
import io.github.caidue.deuce.coaching.domain.PayoutDue;
import io.quarkiverse.temporal.TemporalActivityStub;
import io.temporal.workflow.Async;
import io.temporal.workflow.Promise;
import java.util.List;
import java.util.UUID;

/**
 * Runs {@link LessonCancellationSaga} durably (ADR 0021). Every step is retried with backoff and without limit: after
 * the pivot a cancellation can only be delayed, never refused.
 */
public class LessonCancellationWorkflowImpl implements LessonCancellationWorkflow {

    @TemporalActivityStub(startToCloseTimeout = "10s", retryInitialInterval = "1s", retryMaximumInterval = "10s")
    LessonActivities steps;

    /** Reversals run side by side and wait longer between tries, like the payouts. */
    @TemporalActivityStub(startToCloseTimeout = "10s", retryInitialInterval = "1s", retryMaximumInterval = "30s")
    LessonActivities reversals;

    @Override
    public LessonOutcome run(CancellationRequest request) {
        return new LessonCancellationSaga(new ActivitySteps()).run(request);
    }

    private final class ActivitySteps implements CancellationSteps {

        @Override
        public void cancelCourt(UUID lessonId, UUID bookingId, String reason) {
            steps.cancelCourt(lessonId, bookingId, reason);
        }

        @Override
        public void refundPlayer(UUID lessonId, UUID bookingId, long refundCents) {
            steps.refundPlayer(lessonId, bookingId, refundCents);
        }

        @Override
        public void reversePayouts(UUID lessonId, List<PayoutDue> payouts) {
            List<Promise<Void>> reversed = payouts.stream()
                    .map(payout -> Async.procedure(reversals::reversePayout, lessonId, payout))
                    .toList();
            Promise.allOf(reversed).get();
        }

        @Override
        public void close(UUID lessonId) {
            steps.closeLesson(lessonId);
        }
    }
}
