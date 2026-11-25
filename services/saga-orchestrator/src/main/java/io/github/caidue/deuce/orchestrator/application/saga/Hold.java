package io.github.caidue.deuce.orchestrator.application.saga;

import java.util.List;

/** Result of saga step 1: held with the shares to charge, or rejected with a reason. */
public record Hold(boolean held, String rejection, List<ShareDue> shares) {

    public static Hold held(List<ShareDue> shares) {
        return new Hold(true, null, List.copyOf(shares));
    }

    public static Hold rejected(String reason) {
        return new Hold(false, reason, List.of());
    }
}
