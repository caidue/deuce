package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import java.util.Optional;

/** Where a doubles booking stands: PENDING (saga running), CONFIRMED or FAILED (with a reason). */
public record DoublesBookingResult(BookingId bookingId, String status, Optional<String> failureReason) {

    static DoublesBookingResult of(Booking booking) {
        String status = switch (booking.status()) {
            case HELD -> "PENDING";
            case CONFIRMED -> "CONFIRMED";
            case FAILED, CANCELLED -> "FAILED";
            case RAINED_OUT -> "RAINED_OUT";
        };
        return new DoublesBookingResult(booking.id(), status, Optional.ofNullable(booking.failureReason()));
    }

    public boolean failed() {
        return status.equals("FAILED");
    }
}
