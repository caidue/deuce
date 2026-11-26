package io.github.caidue.deuce.tournament.domain;

import java.util.Objects;

/** A player who wants to enter, as player-service knows them: only members enter tournaments. */
public record Entrant(String playerId, int rating, boolean member) {

    public Entrant {
        Objects.requireNonNull(playerId, "playerId");
    }
}
