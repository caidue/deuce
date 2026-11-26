package io.github.caidue.deuce.player.application.command;

import io.github.caidue.deuce.player.application.command.port.PlayerRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/** Registers a player or changes the membership. */
@ApplicationScoped
public class RegisterPlayerUseCase {

    private final PlayerRepository players;

    RegisterPlayerUseCase(PlayerRepository players) {
        this.players = players;
    }

    @Transactional
    public void handle(RegisterPlayerCommand command) {
        players.register(command.playerId(), command.name(), command.membership(), command.rating());
    }
}
