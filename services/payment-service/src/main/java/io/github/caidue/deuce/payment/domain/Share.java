package io.github.caidue.deuce.payment.domain;

import java.util.Objects;

/** What one player owes for a booking. */
public record Share(String playerId, long amountCents) {

    public Share {
        Objects.requireNonNull(playerId, "playerId");
        if (amountCents <= 0) {
            throw new IllegalArgumentException("a share must be positive");
        }
    }
}
