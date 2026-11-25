package io.github.caidue.deuce.booking.domain;

import io.github.caidue.deuce.booking.domain.BookingEvent.BookingCancelled;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingConfirmed;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingHeld;
import io.github.caidue.deuce.booking.domain.BookingRejectedException.Reason;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A player's booking of one slot. It starts as a hold that expires, and becomes a booking once confirmed.
 *
 * <p>The Redis hold keeps other players away while the booking is {@link BookingStatus#HELD}; this aggregate
 * decides what is allowed and records what happened as {@link BookingEvent}s.
 */
public final class Booking {

    private final BookingId id;
    private final Slot slot;
    private final PlayerId player;
    private final Instant holdExpiresAt;
    private final long version;
    private BookingStatus status;
    private final List<BookingEvent> events = new ArrayList<>();

    private Booking(BookingId id, Slot slot, PlayerId player, BookingStatus status, Instant holdExpiresAt, long version) {
        this.id = Objects.requireNonNull(id, "id");
        this.slot = Objects.requireNonNull(slot, "slot");
        this.player = Objects.requireNonNull(player, "player");
        this.status = Objects.requireNonNull(status, "status");
        this.holdExpiresAt = Objects.requireNonNull(holdExpiresAt, "holdExpiresAt");
        this.version = version;
    }

    public static Booking hold(BookingId id, Slot slot, PlayerId player, Instant holdExpiresAt, Instant now) {
        if (!slot.startsAt().isAfter(now)) {
            throw new BookingRejectedException(Reason.SLOT_IN_PAST, "The slot started at " + slot.startsAt());
        }
        if (!holdExpiresAt.isAfter(now)) {
            throw new IllegalArgumentException("a hold must expire in the future");
        }
        Booking booking = new Booking(id, slot, player, BookingStatus.HELD, holdExpiresAt, 0);
        booking.events.add(new BookingHeld(id, slot, player, holdExpiresAt, now));
        return booking;
    }

    /** Rebuilds a booking from storage. Records no events. */
    public static Booking restore(
            BookingId id, Slot slot, PlayerId player, BookingStatus status, Instant holdExpiresAt, long version) {
        return new Booking(id, slot, player, status, holdExpiresAt, version);
    }

    public void confirm(Instant now) {
        requireStatus(BookingStatus.HELD, "confirm");
        if (!now.isBefore(holdExpiresAt)) {
            throw new BookingRejectedException(Reason.HOLD_EXPIRED, "The hold on booking %s expired at %s"
                    .formatted(id, holdExpiresAt));
        }
        status = BookingStatus.CONFIRMED;
        events.add(new BookingConfirmed(id, slot, player, now));
    }

    public void cancel(Instant now) {
        if (status == BookingStatus.CANCELLED) {
            throw new BookingRejectedException(Reason.INVALID_STATE, "Booking %s is already cancelled".formatted(id));
        }
        status = BookingStatus.CANCELLED;
        events.add(new BookingCancelled(id, slot, player, now));
    }

    /** Returns the events recorded since the last call, so they are published once. */
    public List<BookingEvent> pullEvents() {
        List<BookingEvent> pulled = List.copyOf(events);
        events.clear();
        return pulled;
    }

    private void requireStatus(BookingStatus expected, String action) {
        if (status != expected) {
            throw new BookingRejectedException(Reason.INVALID_STATE,
                    "Cannot %s booking %s: it is %s".formatted(action, id, status));
        }
    }

    public BookingId id() {
        return id;
    }

    public Slot slot() {
        return slot;
    }

    public PlayerId player() {
        return player;
    }

    public BookingStatus status() {
        return status;
    }

    public Instant holdExpiresAt() {
        return holdExpiresAt;
    }

    public long version() {
        return version;
    }
}
