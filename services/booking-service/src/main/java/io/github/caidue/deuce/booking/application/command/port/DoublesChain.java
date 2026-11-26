package io.github.caidue.deuce.booking.application.command.port;

import io.github.caidue.deuce.booking.domain.Booking;
import java.util.Optional;

/**
 * The first link of the sync choreography (Phone Tag, Time Travel; ADR 0012): player-service reserves quota and passes
 * the booking on to payment-service, which charges and asks booking-service to confirm. Answers how the chain ended.
 */
public interface DoublesChain {

    /** Waits for the whole chain. Throws if player-service cannot be reached. */
    Outcome start(Booking heldBooking);

    /** status CONFIRMED or FAILED. */
    record Outcome(String status, Optional<String> failureReason) {

        public boolean confirmed() {
            return "CONFIRMED".equals(status);
        }
    }
}
