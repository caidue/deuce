package io.github.caidue.deuce.player.adapter.in.rest;

import io.github.caidue.deuce.player.adapter.in.rest.contract.model.Player;
import io.github.caidue.deuce.player.adapter.in.rest.contract.model.PlayerRegistration;
import io.github.caidue.deuce.player.adapter.in.rest.contract.resources.PlayersResource;
import io.github.caidue.deuce.player.application.command.RegisterPlayerCommand;
import io.github.caidue.deuce.player.application.command.RegisterPlayerUseCase;
import io.github.caidue.deuce.player.application.query.GetPlayerQuery;
import io.github.caidue.deuce.player.application.query.GetPlayerQueryHandler;
import io.github.caidue.deuce.player.application.query.ListPlayersQuery;
import io.github.caidue.deuce.player.application.query.ListPlayersQueryHandler;
import io.github.caidue.deuce.player.application.query.view.PlayerView;
import io.github.caidue.deuce.player.domain.Membership;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.OptionalInt;

public class PlayersApi implements PlayersResource {

    private final ListPlayersQueryHandler listPlayers;
    private final GetPlayerQueryHandler getPlayer;
    private final RegisterPlayerUseCase registerPlayer;

    PlayersApi(ListPlayersQueryHandler listPlayers, GetPlayerQueryHandler getPlayer, RegisterPlayerUseCase registerPlayer) {
        this.listPlayers = listPlayers;
        this.getPlayer = getPlayer;
        this.registerPlayer = registerPlayer;
    }

    @Override
    public List<Player> listPlayers() {
        return listPlayers.handle(new ListPlayersQuery()).stream().map(PlayersApi::toContract).toList();
    }

    @Override
    public Player getPlayer(String playerId) {
        return getPlayer.handle(new GetPlayerQuery(playerId)).map(PlayersApi::toContract)
                .orElseThrow(() -> new PlayerNotFoundException(playerId));
    }

    @Override
    public Response registerPlayer(String playerId, PlayerRegistration registration) {
        Membership membership;
        try {
            membership = Membership.valueOf(registration.getMembership());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BadRequestException("membership must be MEMBER, GUEST or NONE");
        }
        OptionalInt rating = registration.getRating() == null ? OptionalInt.empty() : OptionalInt.of(registration.getRating());
        try {
            registerPlayer.handle(new RegisterPlayerCommand(playerId, registration.getName(), membership, rating));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException(e.getMessage());
        }
        return Response.noContent().build();
    }

    private static Player toContract(PlayerView view) {
        return new Player().id(view.id()).name(view.name()).membership(view.membership()).rating(view.rating())
                .maxOpenBookings(view.maxOpenBookings()).openBookings(view.openBookings());
    }
}
