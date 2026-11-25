package io.github.caidue.deuce.booking.domain;

import java.time.Instant;

/** Facts about a booking. The outbound messaging adapter maps them to the event contracts. */
public sealed interface BookingEvent {

    BookingId bookingId();

    Slot slot();

    PlayerId player();

    Instant occurredAt();

    record BookingHeld(BookingId bookingId, Slot slot, PlayerId player, Instant holdExpiresAt, Instant occurredAt)
            implements BookingEvent {}

    record BookingConfirmed(BookingId bookingId, Slot slot, PlayerId player, Instant occurredAt)
            implements BookingEvent {}

    record BookingCancelled(BookingId bookingId, Slot slot, PlayerId player, Instant occurredAt)
            implements BookingEvent {}
}
