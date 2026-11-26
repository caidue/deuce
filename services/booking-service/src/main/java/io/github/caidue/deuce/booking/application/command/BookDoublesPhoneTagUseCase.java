package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Phone Tag saga (sync, atomic, choreographed; ADR 0012): hold the slot, then call player-service, which calls
 * payment-service, which calls booking-service back to confirm. The client waits for the whole chain.
 */
@ApplicationScoped
public class BookDoublesPhoneTagUseCase {

    static final String SAGA_TYPE = "phone-tag";

    private final DoublesHolding holding;
    private final DoublesChaining chaining;
    private final DoublesReading reading;

    BookDoublesPhoneTagUseCase(DoublesHolding holding, DoublesChaining chaining, DoublesReading reading) {
        this.holding = holding;
        this.chaining = chaining;
        this.reading = reading;
    }

    public DoublesBookingResult handle(BookDoublesPhoneTagCommand command) {
        Booking booking = holding.holdAndCommit(BookingId.newId(), command.court(), command.startsAt(),
                command.players(), SAGA_TYPE, false);
        chaining.run(booking);
        return DoublesBookingResult.of(reading.current(booking.id()));
    }
}
