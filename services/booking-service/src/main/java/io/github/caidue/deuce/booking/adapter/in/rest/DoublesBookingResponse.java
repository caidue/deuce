package io.github.caidue.deuce.booking.adapter.in.rest;

import io.github.caidue.deuce.booking.application.command.DoublesBookingResult;
import java.util.UUID;

/** status: PENDING, CONFIRMED or FAILED. */
public record DoublesBookingResponse(UUID bookingId, String sagaType, String status, String failureReason) {

    static DoublesBookingResponse of(DoublesBookingResult result, String sagaType) {
        return new DoublesBookingResponse(result.bookingId().value(), sagaType, result.status(),
                result.failureReason().orElse(null));
    }
}
