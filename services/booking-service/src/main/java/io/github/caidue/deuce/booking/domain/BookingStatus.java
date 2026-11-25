package io.github.caidue.deuce.booking.domain;

public enum BookingStatus {
    HELD,
    CONFIRMED,
    CANCELLED,
    /** A doubles booking whose saga failed; its hold is released. */
    FAILED
}
