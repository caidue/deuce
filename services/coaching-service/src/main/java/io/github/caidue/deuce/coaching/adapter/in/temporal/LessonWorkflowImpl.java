package io.github.caidue.deuce.coaching.adapter.in.temporal;

import io.github.caidue.deuce.coaching.application.saga.CourtHold;
import io.github.caidue.deuce.coaching.application.saga.LessonOutcome;
import io.github.caidue.deuce.coaching.application.saga.LessonRequest;
import io.github.caidue.deuce.coaching.application.saga.LessonSaga;
import io.github.caidue.deuce.coaching.application.saga.LessonSteps;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import io.github.caidue.deuce.coaching.domain.PayoutDue;
import io.quarkiverse.temporal.TemporalActivityStub;
import io.temporal.workflow.Async;
import io.temporal.workflow.Promise;
import java.util.List;
import java.util.UUID;

/**
 * Runs {@link LessonSaga} durably (ADR 0018). Every step is an activity: after a crash Temporal replays the recorded
 * steps and goes on with the next. Technical failures are retried with backoff and without limit, which is what makes
 * the steps after the pivot safe: a payout waits for the provider, it is never given up.
 */
public class LessonWorkflowImpl implements LessonWorkflow {

    @TemporalActivityStub(startToCloseTimeout = "10s", retryInitialInterval = "1s", retryMaximumInterval = "10s")
    LessonActivities steps;

    /** Payouts run side by side and wait longer between tries: a payee may be unreachable for a while. */
    @TemporalActivityStub(startToCloseTimeout = "10s", retryInitialInterval = "1s", retryMaximumInterval = "30s")
    LessonActivities payouts;

    @Override
    public LessonOutcome run(LessonRequest request) {
        return new LessonSaga(new ActivitySteps()).run(request);
    }

    private final class ActivitySteps implements LessonSteps {

        @Override
        public CourtHold holdCourt(LessonRequest request) {
            return steps.holdCourt(request);
        }

        @Override
        public StepResult confirmCourt(UUID lessonId, UUID bookingId) {
            return steps.confirmCourt(lessonId, bookingId);
        }

        @Override
        public StepResult chargePlayer(LessonRequest request, UUID bookingId) {
            return steps.chargePlayer(request, bookingId);
        }

        @Override
        public void markBooked(UUID lessonId) {
            steps.markBooked(lessonId);
        }

        @Override
        public void payOut(UUID lessonId, List<PayoutDue> due) {
            List<Promise<Void>> paid = due.stream()
                    .map(payout -> Async.procedure(payouts::payOut, lessonId, payout))
                    .toList();
            Promise.allOf(paid).get();
        }

        @Override
        public void markSettled(UUID lessonId) {
            steps.markSettled(lessonId);
        }

        @Override
        public void cancelCourt(UUID lessonId, UUID bookingId, String reason) {
            steps.cancelCourt(lessonId, bookingId, reason);
        }

        @Override
        public void failLesson(UUID lessonId, String reason) {
            steps.failLesson(lessonId, reason);
        }
    }
}
