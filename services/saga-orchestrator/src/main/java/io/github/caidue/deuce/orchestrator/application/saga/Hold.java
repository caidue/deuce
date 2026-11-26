package io.github.caidue.deuce.orchestrator.application.saga;

import java.time.Instant;
import java.util.List;

/**
 * Result of saga step 1: held with the end of the slot and the shares to charge, or rejected with a reason.
 */
public record Hold(boolean held, String rejection, Instant slotEndsAt, List<ShareDue> shares) {

    public static Hold held(Instant slotEndsAt, List<ShareDue> shares) {
        return new Hold(true, null, slotEndsAt, List.copyOf(shares));
    }

    public static Hold rejected(String reason) {
        return new Hold(false, reason, null, List.of());
    }
}
