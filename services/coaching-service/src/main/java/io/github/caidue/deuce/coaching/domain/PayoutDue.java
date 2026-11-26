package io.github.caidue.deuce.coaching.domain;

import java.util.Objects;

/** A part of a lesson's price that payment-service pays out to {@code payee} once the player has paid. */
public record PayoutDue(String payee, long amountCents) {

    public PayoutDue {
        Objects.requireNonNull(payee, "payee");
        if (amountCents <= 0) {
            throw new IllegalArgumentException("a payout is positive");
        }
    }
}
