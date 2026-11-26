package io.github.caidue.deuce.coaching.application.query.view;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LessonView(UUID id, String coachId, String playerId, String courtId, Instant startsAt, long priceCents,
                         long courtFeeCents, String status, UUID bookingId, String failureReason,
                         long cancellationFeeCents) {

    /** Mirrors Lesson.payouts: the club gets the court fee, the coach the rest. */
    public List<PayoutDueView> payouts() {
        return List.of(new PayoutDueView("coach:" + coachId, priceCents - courtFeeCents),
                new PayoutDueView("club", courtFeeCents));
    }
}
