package io.github.caidue.deuce.lab.application.command.port;

import java.util.List;
import java.util.UUID;

/** player-service, as the lab uses it. */
public interface PlayerRegistry {

    /** Registers fresh players with these memberships for the run and returns their ids, in order. */
    List<String> registerFresh(UUID runId, List<String> memberships);

    boolean quotaReserved(UUID bookingId);
}
