package io.github.caidue.deuce.lab.application.command.port;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** coaching-service (ADR 0018), as the lab uses it: book a lesson and follow it. */
public interface CoachingDesk {

    /** Books the lesson; the answer comes once it is past the pivot or failed. Empty if the coach is busy then. */
    Optional<Lesson> book(String coachId, String playerId, String courtId, Instant startsAt);

    Optional<Lesson> lesson(UUID lessonId);

    /** Cancels a settled lesson (ADR 0021); the answer comes once the money went back, or after coaching-service's wait. */
    Lesson cancel(UUID lessonId);

    /** status PENDING, BOOKED, SETTLED or FAILED. */
    /** {@code cancellationFeeCents}: what the club keeps of a late cancellation (ADR 0022). */
    record Lesson(UUID id, String status, String failureReason, UUID bookingId, long priceCents, long cancellationFeeCents) {

        public Lesson(UUID id, String status, String failureReason, UUID bookingId, long priceCents) {
            this(id, status, failureReason, bookingId, priceCents, 0);
        }


        public boolean finished() {
            return "SETTLED".equals(status) || "FAILED".equals(status);
        }

        public boolean refunded() {
            return "REFUNDED".equals(status);
        }
    }
}
