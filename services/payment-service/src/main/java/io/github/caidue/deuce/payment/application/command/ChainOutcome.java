package io.github.caidue.deuce.payment.application.command;

import java.util.Optional;
import java.util.UUID;

/** How a sync choreography chain ended (ADR 0012). status CONFIRMED or FAILED. */
public record ChainOutcome(UUID bookingId, String status, Optional<String> failureReason) {

    public static ChainOutcome confirmed(UUID bookingId) {
        return new ChainOutcome(bookingId, "CONFIRMED", Optional.empty());
    }

    public static ChainOutcome failed(UUID bookingId, String reason) {
        return new ChainOutcome(bookingId, "FAILED", Optional.of(reason));
    }

    public boolean isConfirmed() {
        return "CONFIRMED".equals(status);
    }
}
