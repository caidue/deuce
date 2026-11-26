package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BackgroundWork;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Time Travel saga (sync, eventual, choreographed; ADR 0012): the Phone Tag call chain, started in the background
 * after the client got 202 PENDING.
 */
@ApplicationScoped
public class BookDoublesTimeTravelUseCase {

    static final String SAGA_TYPE = "time-travel";

    private final DoublesHolding holding;
    private final DoublesChaining chaining;
    private final BackgroundWork background;

    BookDoublesTimeTravelUseCase(DoublesHolding holding, DoublesChaining chaining, BackgroundWork background) {
        this.holding = holding;
        this.chaining = chaining;
        this.background = background;
    }

    public DoublesBookingResult handle(BookDoublesTimeTravelCommand command) {
        Booking booking = holding.holdAndCommit(BookingId.newId(), command.court(), command.startsAt(),
                command.players(), SAGA_TYPE, false);
        background.run(() -> chaining.run(booking));
        return DoublesBookingResult.of(booking);
    }
}
