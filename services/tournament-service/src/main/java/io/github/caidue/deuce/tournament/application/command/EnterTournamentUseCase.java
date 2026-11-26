package io.github.caidue.deuce.tournament.application.command;

import io.github.caidue.deuce.tournament.application.command.port.Players;
import io.github.caidue.deuce.tournament.domain.EntryRefused;
import io.github.caidue.deuce.tournament.domain.Entrant;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;

/**
 * A member enters (ADR 0017): player-service tells the membership and the rating, then the tournament's lock
 * decides the place. A stronger entrant can move the weakest player of a full draw to the waitlist.
 */
@ApplicationScoped
public class EnterTournamentUseCase {

    private final Players players;
    private final Entering entering;
    private final Clock clock;

    EnterTournamentUseCase(Players players, Entering entering, Clock clock) {
        this.players = players;
        this.entering = entering;
        this.clock = clock;
    }

    public EntryOutcome handle(EnterTournamentCommand command) {
        Entrant entrant = players.find(command.playerId()).orElseThrow(() -> new EntryRefused(
                EntryRefused.Reason.PLAYER_NOT_FOUND, "No player " + command.playerId()));
        return entering.enter(command.tournamentId(), entrant, clock.instant());
    }
}
