package io.github.caidue.deuce.booking.domain;

import java.util.Objects;

public record Court(CourtId id, OpeningHours openingHours) {

    public Court {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(openingHours, "openingHours");
    }

    public void requireOpen(Slot slot) {
        if (!slot.court().equals(id)) {
            throw new IllegalArgumentException("slot " + slot + " is not on court " + id.value());
        }
        if (!openingHours.contains(slot)) {
            throw new BookingRejectedException(BookingRejectedException.Reason.OUTSIDE_OPENING_HOURS,
                    "Court %s is open %s–%s (%s)".formatted(
                            id.value(), openingHours.opensAt(), openingHours.closesAt(), openingHours.zone()));
        }
    }
}
