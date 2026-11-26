package io.github.caidue.deuce.booking.application.command.port;

import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.PlayerId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** saga-orchestrator runs the Epic saga (sync, atomic, orchestrated) and answers when it is done. */
public interface EpicSagaOrchestrator {

    Outcome run(Request request);

    record Request(BookingId bookingId, CourtId court, Instant startsAt, List<PlayerId> players) {}

    /** status is CONFIRMED, FAILED, or PENDING if the saga did not finish while we waited. */
    record Outcome(String status, Optional<String> failureReason) {}
}
