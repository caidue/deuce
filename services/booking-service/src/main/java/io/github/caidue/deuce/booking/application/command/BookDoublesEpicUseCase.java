package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.EpicSagaOrchestrator;
import io.github.caidue.deuce.booking.domain.BookingId;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Epic saga (sync, atomic, orchestrated): hand the whole booking to saga-orchestrator and wait for the outcome.
 * The orchestrator calls back into booking-service for the hold, the confirmation or the failure.
 * No transaction here: the orchestrator's calls must see each other's commits while this request waits.
 */
@ApplicationScoped
public class BookDoublesEpicUseCase {

    static final String SAGA_TYPE = "epic";

    private final EpicSagaOrchestrator orchestrator;

    BookDoublesEpicUseCase(EpicSagaOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    public DoublesBookingResult handle(BookDoublesEpicCommand command) {
        BookingId id = BookingId.newId();
        EpicSagaOrchestrator.Outcome outcome = orchestrator.run(
                new EpicSagaOrchestrator.Request(id, command.court(), command.startsAt(), command.players()));
        return new DoublesBookingResult(id, outcome.status(), outcome.failureReason());
    }
}
