package io.github.caidue.deuce.lab.application.command.port;

import io.github.caidue.deuce.lab.domain.NetworkFault;

/** Faults on the network between services (Toxiproxy in compose and the system tests). */
public interface NetworkFaults {

    /** Applies the fault. A CUT link is restored after the fault's duration; then {@code whenRestored} runs. */
    void apply(NetworkFault fault, Runnable whenRestored);

    /** Removes every fault from every link. */
    void clear();
}
