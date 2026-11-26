package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.SagaOrchestrator;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

/**
 * Fantasy Fiction saga (async, atomic, orchestrated; ADR 0012): hold the slot, then saga-orchestrator finishes the
 * booking with Kafka commands to the participants while the client waits for the outcome.
 */
@ApplicationScoped
public class BookDoublesFantasyFictionUseCase {

    static final String SAGA_TYPE = "fantasy-fiction";
    private static final Logger LOG = Logger.getLogger(BookDoublesFantasyFictionUseCase.class);

    private final DoublesHolding holding;
    private final DoublesFailing failing;
    private final SagaOrchestrator orchestrator;

    BookDoublesFantasyFictionUseCase(DoublesHolding holding, DoublesFailing failing, SagaOrchestrator orchestrator) {
        this.holding = holding;
        this.failing = failing;
        this.orchestrator = orchestrator;
    }

    public DoublesBookingResult handle(BookDoublesFantasyFictionCommand command) {
        Booking booking = holding.holdAndCommit(BookingId.newId(), command.court(), command.startsAt(),
                command.players(), SAGA_TYPE, false);
        SagaOrchestrator.Outcome outcome;
        try {
            outcome = orchestrator.runAsync(booking);
        } catch (RuntimeException e) {
            LOG.warnf("saga-orchestrator did not run booking %s: %s", booking.id(), e.getMessage());
            return DoublesBookingResult.of(failing.fail(booking.id(), "ORCHESTRATOR_UNAVAILABLE"));
        }
        return new DoublesBookingResult(booking.id(), outcome.status(), outcome.failureReason());
    }
}
