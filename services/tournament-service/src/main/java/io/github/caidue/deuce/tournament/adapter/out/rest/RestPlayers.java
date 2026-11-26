package io.github.caidue.deuce.tournament.adapter.out.rest;

import io.github.caidue.deuce.tournament.adapter.out.rest.player.contract.api.PlayersApi;
import io.github.caidue.deuce.tournament.adapter.out.rest.player.contract.model.Player;
import io.github.caidue.deuce.tournament.application.command.port.Players;
import io.github.caidue.deuce.tournament.domain.Entrant;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import java.util.Optional;
import org.eclipse.microprofile.rest.client.inject.RestClient;

/** player-service (contracts/openapi/player-service.yaml): membership and rating of one player. */
@ApplicationScoped
class RestPlayers implements Players {

    private final PlayersApi players;

    RestPlayers(@RestClient PlayersApi players) {
        this.players = players;
    }

    @Override
    public Optional<Entrant> find(String playerId) {
        try {
            Player player = players.getPlayer(playerId);
            return Optional.of(new Entrant(player.getId(), player.getRating(), "MEMBER".equals(player.getMembership())));
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }
}
