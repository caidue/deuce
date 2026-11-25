package io.github.caidue.deuce.booking.domain;

public class BookingNotFoundException extends RuntimeException {

    public BookingNotFoundException(BookingId id) {
        super("No booking " + id);
    }
}
