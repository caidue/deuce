package io.github.caidue.deuce.booking.domain;

import java.util.Objects;

/** The player as booking sees it: only an id. Player data lives in player-service. */
public record PlayerId(String value) {

    public PlayerId {
        Objects.requireNonNull(value, "player id");
        if (value.isBlank()) {
            throw new IllegalArgumentException("player id must not be blank");
        }
    }
}
