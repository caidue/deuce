package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BookingRepository;
import io.github.caidue.deuce.booking.application.command.port.BookingEventPublisher;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/**
 * Orchestrated sagas, step 1: the orchestrator asks booking-service to hold the slot. Idempotent per booking id,
 * because the orchestrator retries steps.
 */
@ApplicationScoped
public class HoldDoublesUseCase {

    private final BookingRepository bookings;
    private final DoublesHolding holding;
    private final BookingEventPublisher events;

    HoldDoublesUseCase(BookingRepository bookings, DoublesHolding holding, BookingEventPublisher events) {
        this.bookings = bookings;
        this.holding = holding;
        this.events = events;
    }

    @Transactional
    public HeldDoubles handle(HoldDoublesCommand command) {
        return bookings.find(command.bookingId())
                .map(HeldDoubles::of)
                .orElseGet(() -> {
                    var booking = holding.hold(command.bookingId(), command.court(), command.startsAt(),
                            command.players(), command.sagaType());
                    events.publish(booking.pullEvents());
                    return HeldDoubles.of(booking);
                });
    }
}
