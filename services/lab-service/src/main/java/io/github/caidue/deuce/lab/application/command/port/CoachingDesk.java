package io.github.caidue.deuce.lab.application.command.port;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** coaching-service (ADR 0018), as the lab uses it: book a lesson and follow it. */
public interface CoachingDesk {

    /** Books the lesson; the answer comes once it is past the pivot or failed. Empty if the coach is busy then. */
    Optional<Lesson> book(String coachId, String playerId, String courtId, Instant startsAt);

    Optional<Lesson> lesson(UUID lessonId);

    /** status PENDING, BOOKED, SETTLED or FAILED. */
    record Lesson(UUID id, String status, String failureReason, UUID bookingId, long priceCents) {

        public boolean finished() {
            return "SETTLED".equals(status) || "FAILED".equals(status);
        }
    }
}
