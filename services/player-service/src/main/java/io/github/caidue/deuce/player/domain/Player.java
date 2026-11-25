package io.github.caidue.deuce.player.domain;

import java.util.Objects;
import java.util.Optional;

/** A player with the number of bookings currently holding quota. */
public record Player(String id, String name, Membership membership, int openBookings) {

    public Player {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(membership, "membership");
    }

    /** Why this player may not take one more booking, if not. */
    public Optional<QuotaRejection.Reason> refusal() {
        if (membership == Membership.NONE) {
            return Optional.of(QuotaRejection.Reason.NO_MEMBERSHIP);
        }
        if (openBookings >= membership.maxOpenBookings()) {
            return Optional.of(QuotaRejection.Reason.QUOTA_EXCEEDED);
        }
        return Optional.empty();
    }
}
