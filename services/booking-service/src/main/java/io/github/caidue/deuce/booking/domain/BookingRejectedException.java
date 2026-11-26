package io.github.caidue.deuce.booking.domain;

/** A booking rule says no. Adapters map the reason to a response (HTTP status, saga reply …). */
public class BookingRejectedException extends RuntimeException {

    public enum Reason {
        UNKNOWN_COURT,
        NOT_ON_FULL_HOUR,
        OUTSIDE_OPENING_HOURS,
        SLOT_IN_PAST,
        INVALID_PLAYERS,
        SLOT_BOOKED,
        SLOT_HELD,
        HOLD_EXPIRED,
        /** It rains over the outdoor court at that time (ADR 0013). */
        RAINING,
        INVALID_STATE
    }

    private final Reason reason;

    public BookingRejectedException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
