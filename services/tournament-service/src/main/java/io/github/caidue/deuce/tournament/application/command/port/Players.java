package io.github.caidue.deuce.tournament.application.command.port;

import io.github.caidue.deuce.tournament.domain.Entrant;
import java.util.Optional;

/** player-service: membership and rating. */
public interface Players {

    Optional<Entrant> find(String playerId);
}
