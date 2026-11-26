package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BookingEventPublisher;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/**
 * Anthology saga (async, eventual, choreographed): hold the slot and announce DoublesBookingRequested in the same
 * transaction. player-service and payment-service react on their own; booking-service later reacts to their
 * events (QuotaRejected, PaymentsCompleted, PaymentsFailed). Nobody coordinates; the caller gets PENDING.
 */
@ApplicationScoped
public class BookDoublesAnthologyUseCase {

    static final String SAGA_TYPE = "anthology";

    private final DoublesHolding holding;
    private final BookingEventPublisher events;
    private final SagaStepLog steps;
    private final Clock clock;

    BookDoublesAnthologyUseCase(DoublesHolding holding, BookingEventPublisher events, SagaStepLog steps,
                                Clock clock) {
        this.holding = holding;
        this.events = events;
        this.steps = steps;
        this.clock = clock;
    }

    @Transactional
    public DoublesBookingResult handle(BookDoublesAnthologyCommand command) {
        Booking booking = holding.hold(BookingId.newId(), command.court(), command.startsAt(), command.players(),
                SAGA_TYPE);
        booking.requestParticipants(clock.instant());
        events.publish(booking.pullEvents());
        steps.record(holding.heldStep(booking));
        return DoublesBookingResult.of(booking);
    }
}
