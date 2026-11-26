package io.github.caidue.deuce.payment.application.command.port;

import java.util.Set;

/** Fault settings of the simulated provider, for the lab and tests. */
public record ProviderFaults(Set<String> declinedPlayers, long delayMillis, Set<String> unreachablePayees) {

    public static final ProviderFaults NONE = new ProviderFaults(Set.of(), 0, Set.of());

    public ProviderFaults {
        declinedPlayers = Set.copyOf(declinedPlayers);
        unreachablePayees = Set.copyOf(unreachablePayees);
        if (delayMillis < 0) {
            throw new IllegalArgumentException("delay must not be negative");
        }
    }
}
