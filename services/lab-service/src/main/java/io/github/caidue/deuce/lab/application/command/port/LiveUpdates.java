package io.github.caidue.deuce.lab.application.command.port;

import io.github.caidue.deuce.lab.domain.Fault;
import io.github.caidue.deuce.lab.domain.Run;
import io.github.caidue.deuce.lab.domain.SagaStep;
import java.util.List;

/** Pushes changes to the UI's live stream. Best effort: a slow client misses updates, the lab carries on. */
public interface LiveUpdates {

    void step(SagaStep step);

    void run(Run run, List<String> playerIds);

    /** A network fault started or ended. */
    void fault(Fault fault, boolean active);

    /** The gateway answered a booking attempt of the player (rush hour, ADR 0014). */
    void gate(String playerId, String courtId, int status);

    /** A tournament's entry list as tournament-service shows it now, after {@code playerId}'s entry or withdrawal. */
    void board(TournamentDesk.Board board, String playerId, String change);
}
