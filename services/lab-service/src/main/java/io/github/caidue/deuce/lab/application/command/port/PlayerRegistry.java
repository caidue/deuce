package io.github.caidue.deuce.lab.application.command.port;

import java.util.List;
import java.util.UUID;

/** player-service, as the lab uses it. */
public interface PlayerRegistry {

    /** Registers fresh players with these memberships for the run and returns their ids, in order. */
    List<String> registerFresh(UUID runId, List<String> memberships);

    /** Registers fresh members with these ratings (ADR 0017) and returns their ids, in order. */
    List<String> registerRated(UUID runId, List<Integer> ratings);

    boolean quotaReserved(UUID bookingId);
}
