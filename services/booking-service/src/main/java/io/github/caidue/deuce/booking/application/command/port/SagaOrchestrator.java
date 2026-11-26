package io.github.caidue.deuce.booking.application.command.port;

import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.PlayerId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** saga-orchestrator runs the orchestrated sagas (ADR 0010, ADR 0012). */
public interface SagaOrchestrator {

    /** Epic: runs the saga and answers when it is done (or PENDING if that takes too long). */
    Outcome run(Request request);

    /** Fairy Tale: starts the saga and answers at once. */
    void start(Request request);

    /** Fantasy Fiction: finishes a held booking with Kafka commands and answers when done (or PENDING). */
    Outcome runAsync(Booking heldBooking);

    /** Parallel: finishes a held booking with Kafka commands, started at once. */
    void startAsync(Booking heldBooking);

    record Request(BookingId bookingId, CourtId court, Instant startsAt, List<PlayerId> players) {}

    /** status is CONFIRMED, FAILED, or PENDING if the saga did not finish while we waited. */
    record Outcome(String status, Optional<String> failureReason) {}
}
