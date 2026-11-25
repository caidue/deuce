package io.github.caidue.deuce.lib.testsupport.fixtures.good.application.command;

import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.command.port.BookingRepository;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.domain.Booking;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class HoldCourtUseCase {
    private final BookingRepository bookings;

    public HoldCourtUseCase(BookingRepository bookings) {
        this.bookings = bookings;
    }

    @Transactional
    public void handle(HoldCourtCommand command) {
        Booking booking = bookings.get(command.bookingId());
        booking.hold();
        bookings.save(booking);
    }
}
