package io.github.caidue.deuce.player.domain;

/** Membership decides how many open bookings a player may have at once. */
public enum Membership {
    MEMBER(3),
    GUEST(1),
    NONE(0);

    private final int maxOpenBookings;

    Membership(int maxOpenBookings) {
        this.maxOpenBookings = maxOpenBookings;
    }

    public int maxOpenBookings() {
        return maxOpenBookings;
    }
}
