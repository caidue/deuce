package io.github.caidue.deuce.player.application.command.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The next service in the sync choreography: payment-service charges the shares and has the booking confirmed. */
public interface PaymentChain {

    /** Waits for the rest of the chain. Throws if payment-service cannot be reached. */
    Outcome continueChain(UUID bookingId, String sagaType, List<Share> shares);

    record Share(String playerId, long amountCents) {}

    /** status CONFIRMED or FAILED. */
    record Outcome(String status, Optional<String> failureReason) {}
}
