package io.github.caidue.deuce.lib.testsupport.fixtures.good.application.command;

import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.command.port.BookingRepository;

public class CancelBookingUseCase {
    private final BookingRepository bookings;

    public CancelBookingUseCase(BookingRepository bookings) {
        this.bookings = bookings;
    }

    public void handle(CancelBookingCommand command) {
        bookings.save(bookings.get(command.bookingId()));
    }
}
