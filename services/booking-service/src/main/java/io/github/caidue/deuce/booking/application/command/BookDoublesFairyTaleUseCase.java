package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.SagaOrchestrator;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

/**
 * Fairy Tale saga (sync, eventual, orchestrated; ADR 0012): hold the slot, hand the rest to saga-orchestrator and
 * answer PENDING at once. The orchestrator runs the same workflow as Epic; its hold step finds this hold. If the
 * orchestrator cannot be reached, the booking fails right away instead of waiting for a saga that never starts.
 */
@ApplicationScoped
public class BookDoublesFairyTaleUseCase {

    static final String SAGA_TYPE = "fairy-tale";
    private static final Logger LOG = Logger.getLogger(BookDoublesFairyTaleUseCase.class);

    private final DoublesHolding holding;
    private final DoublesFailing failing;
    private final SagaOrchestrator orchestrator;

    BookDoublesFairyTaleUseCase(DoublesHolding holding, DoublesFailing failing, SagaOrchestrator orchestrator) {
        this.holding = holding;
        this.failing = failing;
        this.orchestrator = orchestrator;
    }

    public DoublesBookingResult handle(BookDoublesFairyTaleCommand command) {
        Booking booking = holding.holdAndCommit(BookingId.newId(), command.court(), command.startsAt(),
                command.players(), SAGA_TYPE, false);
        try {
            orchestrator.start(new SagaOrchestrator.Request(booking.id(), command.court(), command.startsAt(),
                    command.players()));
        } catch (RuntimeException e) {
            LOG.warnf("saga-orchestrator did not start booking %s: %s", booking.id(), e.getMessage());
            return DoublesBookingResult.of(failing.fail(booking.id(), "ORCHESTRATOR_UNAVAILABLE"));
        }
        return DoublesBookingResult.of(booking);
    }
}
