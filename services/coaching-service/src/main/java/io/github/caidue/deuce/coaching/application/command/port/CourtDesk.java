package io.github.caidue.deuce.coaching.application.command.port;

import io.github.caidue.deuce.coaching.application.saga.CourtHold;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import java.time.Instant;
import java.util.UUID;

/** booking-service's singles API: the court of a lesson, booked in the player's name. */
public interface CourtDesk {

    /** Holds the court as booking {@code bookingId}; asking again with the same id returns the same hold. */
    CourtHold hold(UUID bookingId, String courtId, Instant startsAt, String playerId);

    /** Confirms the held court; confirming a confirmed booking again is fine. */
    StepResult confirm(UUID bookingId);

    /** Cancels the court; cancelling a cancelled booking again is fine. */
    void cancel(UUID bookingId);
}
