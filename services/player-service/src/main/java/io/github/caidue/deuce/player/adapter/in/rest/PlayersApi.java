package io.github.caidue.deuce.player.adapter.in.rest;

import io.github.caidue.deuce.player.adapter.in.rest.contract.model.Player;
import io.github.caidue.deuce.player.adapter.in.rest.contract.model.PlayerRegistration;
import io.github.caidue.deuce.player.adapter.in.rest.contract.resources.PlayersResource;
import io.github.caidue.deuce.player.application.command.RegisterPlayerCommand;
import io.github.caidue.deuce.player.application.command.RegisterPlayerUseCase;
import io.github.caidue.deuce.player.application.query.ListPlayersQuery;
import io.github.caidue.deuce.player.application.query.ListPlayersQueryHandler;
import io.github.caidue.deuce.player.domain.Membership;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.core.Response;
import java.util.List;

public class PlayersApi implements PlayersResource {

    private final ListPlayersQueryHandler listPlayers;
    private final RegisterPlayerUseCase registerPlayer;

    PlayersApi(ListPlayersQueryHandler listPlayers, RegisterPlayerUseCase registerPlayer) {
        this.listPlayers = listPlayers;
        this.registerPlayer = registerPlayer;
    }

    @Override
    public List<Player> listPlayers() {
        return listPlayers.handle(new ListPlayersQuery()).stream()
                .map(view -> new Player().id(view.id()).name(view.name()).membership(view.membership())
                        .maxOpenBookings(view.maxOpenBookings()).openBookings(view.openBookings()))
                .toList();
    }

    @Override
    public Response registerPlayer(String playerId, PlayerRegistration registration) {
        Membership membership;
        try {
            membership = Membership.valueOf(registration.getMembership());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BadRequestException("membership must be MEMBER, GUEST or NONE");
        }
        registerPlayer.handle(new RegisterPlayerCommand(playerId, registration.getName(), membership));
        return Response.noContent().build();
    }
}
