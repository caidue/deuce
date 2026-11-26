package io.github.caidue.deuce.player.application.command;

import io.github.caidue.deuce.player.domain.Membership;
import java.util.OptionalInt;

/** Registers a player or changes the membership; without a rating, a new player starts at 1000 and an existing one keeps theirs. */
public record RegisterPlayerCommand(String playerId, String name, Membership membership, OptionalInt rating) {

    public RegisterPlayerCommand {
        rating.ifPresent(value -> {
            if (value < 0 || value > 3000) {
                throw new IllegalArgumentException("rating must be between 0 and 3000");
            }
        });
    }
}
