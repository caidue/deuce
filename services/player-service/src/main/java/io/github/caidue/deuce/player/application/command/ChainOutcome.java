package io.github.caidue.deuce.player.application.command;

import java.util.Optional;
import java.util.UUID;

/** How a sync choreography chain ended, as the next service reported it (ADR 0012). status CONFIRMED or FAILED. */
public record ChainOutcome(UUID bookingId, String status, Optional<String> failureReason) {

    public static ChainOutcome failed(UUID bookingId, String reason) {
        return new ChainOutcome(bookingId, "FAILED", Optional.of(reason));
    }

    public boolean confirmed() {
        return "CONFIRMED".equals(status);
    }
}
