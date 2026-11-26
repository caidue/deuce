package io.github.caidue.deuce.lab.application.command.port;

import io.github.caidue.deuce.lab.domain.Fault;

/** Faults on the network between services (Toxiproxy in compose and the system tests). */
public interface NetworkFaults {

    /** Applies a fault that is {@link Fault#onTheNetwork() on the network}. A CUT link is restored after the fault's duration; then {@code whenRestored} runs. */
    void apply(Fault fault, Runnable whenRestored);

    /** Removes every fault from every link. */
    void clear();
}
