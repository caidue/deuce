package io.github.caidue.deuce.tournament.domain;

import java.util.Objects;

/** A player on a tournament's entry list: their rating when they entered, and their place in the entry order. */
public record Entry(String playerId, int rating, long sequence) {

    public Entry {
        Objects.requireNonNull(playerId, "playerId");
        if (sequence < 1) {
            throw new IllegalArgumentException("sequence starts at 1");
        }
    }
}
