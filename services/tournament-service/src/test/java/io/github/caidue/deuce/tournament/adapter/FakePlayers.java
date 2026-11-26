package io.github.caidue.deuce.tournament.adapter;

import io.github.caidue.deuce.tournament.application.command.port.Players;
import io.github.caidue.deuce.tournament.domain.Entrant;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** player-service for the service tests; its real contract is pinned by PlayersPactTest. */
@Mock
@ApplicationScoped
public class FakePlayers implements Players {

    private final Map<String, Entrant> players = new ConcurrentHashMap<>();

    public void member(String playerId, int rating) {
        players.put(playerId, new Entrant(playerId, rating, true));
    }

    public void guest(String playerId, int rating) {
        players.put(playerId, new Entrant(playerId, rating, false));
    }

    @Override
    public Optional<Entrant> find(String playerId) {
        return Optional.ofNullable(players.get(playerId));
    }
}
