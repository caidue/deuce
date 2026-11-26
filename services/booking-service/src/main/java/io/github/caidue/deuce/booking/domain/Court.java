package io.github.caidue.deuce.booking.domain;

import java.util.Objects;

/** A court; {@code indoor} courts can be played in the rain. */
public record Court(CourtId id, OpeningHours openingHours, long priceCents, boolean indoor) {

    public Court(CourtId id, OpeningHours openingHours, long priceCents) {
        this(id, openingHours, priceCents, false);
    }


    public Court {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(openingHours, "openingHours");
        if (priceCents < 0) {
            throw new IllegalArgumentException("price must not be negative");
        }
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

    /** Rain makes an outdoor court unplayable (ADR 0013). */
    public void requirePlayable(Slot slot, boolean raining) {
        if (raining && !indoor) {
            throw new BookingRejectedException(BookingRejectedException.Reason.RAINING,
                    "It rains over court %s at %s; try an indoor court".formatted(id.value(), slot.startsAt()));
        }
    }
}
