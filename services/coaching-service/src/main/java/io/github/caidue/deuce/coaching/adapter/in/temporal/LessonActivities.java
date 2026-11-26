package io.github.caidue.deuce.coaching.adapter.in.temporal;

import io.github.caidue.deuce.coaching.application.saga.CourtHold;
import io.github.caidue.deuce.coaching.application.saga.LessonRequest;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import io.github.caidue.deuce.coaching.domain.PayoutDue;
import io.temporal.activity.ActivityInterface;
import java.util.UUID;

/** The lesson saga's steps as Temporal activities. Temporal records each result, so a restarted worker never repeats one. */
@ActivityInterface
public interface LessonActivities {

    CourtHold holdCourt(LessonRequest request);

    StepResult confirmCourt(UUID lessonId, UUID bookingId);

    StepResult chargePlayer(LessonRequest request, UUID bookingId);

    void markBooked(UUID lessonId);

    void payOut(UUID lessonId, PayoutDue payout);

    void markSettled(UUID lessonId);

    void cancelCourt(UUID lessonId, UUID bookingId, String reason);

    void failLesson(UUID lessonId, String reason);

    // The cancellation saga (ADR 0021)

    void refundPlayer(UUID lessonId, UUID bookingId, long refundCents);

    void reversePayout(UUID lessonId, PayoutDue payout);

    void closeLesson(UUID lessonId);
}
