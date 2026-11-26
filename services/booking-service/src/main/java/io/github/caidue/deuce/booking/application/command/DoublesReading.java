package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BookingRepository;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.BookingNotFoundException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/**
 * Reads a booking in a transaction of its own, for use cases that wait for other services to change it (not a use
 * case itself). Without it, repeated reads in one request return the first snapshot from the persistence context.
 */
@ApplicationScoped
public class DoublesReading {

    private final BookingRepository bookings;

    DoublesReading(BookingRepository bookings) {
        this.bookings = bookings;
    }

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public Booking current(BookingId id) {
        return bookings.find(id).orElseThrow(() -> new BookingNotFoundException(id));
    }
}
