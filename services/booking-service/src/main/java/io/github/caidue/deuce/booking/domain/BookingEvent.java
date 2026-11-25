package io.github.caidue.deuce.booking.domain;

import java.time.Instant;
import java.util.List;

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

    /** Doubles booking held; asks the participants of a choreographed saga to do their part. */
    record DoublesBookingRequested(BookingId bookingId, Slot slot, PlayerId player, String sagaType,
                                   Instant holdExpiresAt, long priceCents, List<Share> shares, Instant occurredAt)
            implements BookingEvent {}

    record DoublesBookingConfirmed(BookingId bookingId, Slot slot, PlayerId player, List<PlayerId> players,
                                   String sagaType, Instant occurredAt) implements BookingEvent {}

    record DoublesBookingFailed(BookingId bookingId, Slot slot, PlayerId player, List<PlayerId> players,
                                String sagaType, String reason, Instant occurredAt) implements BookingEvent {}
}
