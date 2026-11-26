package io.github.caidue.deuce.lab.application.command.port;

import io.github.caidue.deuce.lab.domain.NetworkFault;
import io.github.caidue.deuce.lab.domain.Run;
import io.github.caidue.deuce.lab.domain.SagaStep;
import java.util.List;

/** Pushes changes to the UI's live stream. Best effort: a slow client misses updates, the lab carries on. */
public interface LiveUpdates {

    void step(SagaStep step);

    void run(Run run, List<String> playerIds);

    /** A network fault started or ended. */
    void fault(NetworkFault fault, boolean active);
}
