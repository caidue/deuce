package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.SagaOrchestrator;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

/**
 * Parallel saga (async, eventual, orchestrated; ADR 0012): hold the slot, let saga-orchestrator command quota and
 * payment at the same time, and answer PENDING at once.
 */
@ApplicationScoped
public class BookDoublesParallelUseCase {

    static final String SAGA_TYPE = "parallel";
    private static final Logger LOG = Logger.getLogger(BookDoublesParallelUseCase.class);

    private final DoublesHolding holding;
    private final DoublesFailing failing;
    private final SagaOrchestrator orchestrator;

    BookDoublesParallelUseCase(DoublesHolding holding, DoublesFailing failing, SagaOrchestrator orchestrator) {
        this.holding = holding;
        this.failing = failing;
        this.orchestrator = orchestrator;
    }

    public DoublesBookingResult handle(BookDoublesParallelCommand command) {
        Booking booking = holding.holdAndCommit(BookingId.newId(), command.court(), command.startsAt(),
                command.players(), SAGA_TYPE, false);
        try {
            orchestrator.startAsync(booking);
        } catch (RuntimeException e) {
            LOG.warnf("saga-orchestrator did not start booking %s: %s", booking.id(), e.getMessage());
            return DoublesBookingResult.of(failing.fail(booking.id(), "ORCHESTRATOR_UNAVAILABLE"));
        }
        return DoublesBookingResult.of(booking);
    }
}
