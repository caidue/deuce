package io.github.caidue.deuce.payment.application.command.port;

import java.util.Optional;
import java.util.UUID;

/** The last link of the sync choreography: booking-service confirms the paid booking, or says why not. */
public interface BookingChain {

    /** Throws if booking-service cannot be reached. Empty when confirmed, otherwise the reason. */
    Optional<String> confirm(UUID bookingId);
}
