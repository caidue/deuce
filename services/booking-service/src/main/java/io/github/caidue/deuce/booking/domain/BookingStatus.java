package io.github.caidue.deuce.booking.domain;

public enum BookingStatus {
    HELD,
    CONFIRMED,
    CANCELLED,
    /** A doubles booking whose saga failed; its hold is released. */
    FAILED,
    /** Rain over an outdoor court (ADR 0013): waiting on the indoor waitlist, still paid for. */
    RAINED_OUT
}
