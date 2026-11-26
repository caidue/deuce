package io.github.caidue.deuce.booking.domain;

import io.github.caidue.deuce.booking.domain.BookingEvent.BookingCancelled;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingConfirmed;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingHeld;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingMovedIndoors;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingRainedOut;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingCancelled;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingConfirmed;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingFailed;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingRequested;
import io.github.caidue.deuce.booking.domain.BookingRejectedException.Reason;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * A booking of one slot. It starts as a hold that expires, and becomes a booking once confirmed.
 *
 * <ul>
 *   <li>{@link Kind#SINGLE}: one player confirms or cancels it (phase 1).</li>
 *   <li>{@link Kind#DOUBLES}: four players share the price; a saga confirms it or fails it (phase 2).</li>
 * </ul>
 *
 * <p>The Redis hold keeps other players away while the booking is {@link BookingStatus#HELD}; this aggregate
 * decides what is allowed and records what happened as {@link BookingEvent}s.
 */
public final class Booking {

    public enum Kind {
        SINGLE,
        DOUBLES
    }

    public static final int DOUBLES_PLAYERS = 4;

    private final BookingId id;
    private Slot slot;
    private final Kind kind;
    private final List<PlayerId> players;
    private final long priceCents;
    private final String sagaType;
    private final Instant holdExpiresAt;
    private final long version;
    private BookingStatus status;
    private String failureReason;
    private Instant rainedOutAt;
    private final List<BookingEvent> events = new ArrayList<>();

    private Booking(BookingId id, Slot slot, Kind kind, List<PlayerId> players, long priceCents, String sagaType,
                    BookingStatus status, String failureReason, Instant holdExpiresAt, long version) {
        this.id = Objects.requireNonNull(id, "id");
        this.slot = Objects.requireNonNull(slot, "slot");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.players = List.copyOf(players);
        this.priceCents = priceCents;
        this.sagaType = sagaType;
        this.status = Objects.requireNonNull(status, "status");
        this.failureReason = failureReason;
        this.holdExpiresAt = Objects.requireNonNull(holdExpiresAt, "holdExpiresAt");
        this.version = version;
        if (this.players.isEmpty()) {
            throw new IllegalArgumentException("a booking has at least one player");
        }
    }

    public static Booking hold(BookingId id, Slot slot, PlayerId player, Instant holdExpiresAt, Instant now) {
        requireFutureHold(slot, holdExpiresAt, now);
        Booking booking = new Booking(id, slot, Kind.SINGLE, List.of(player), 0, null, BookingStatus.HELD, null,
                holdExpiresAt, 0);
        booking.events.add(new BookingHeld(id, slot, player, holdExpiresAt, now));
        return booking;
    }

    /** Holds a slot for four players who share the price. The saga that completes it is named by sagaType. */
    public static Booking holdDoubles(BookingId id, Slot slot, List<PlayerId> players, long priceCents, String sagaType,
                                      Instant holdExpiresAt, Instant now) {
        if (players.size() != DOUBLES_PLAYERS || new HashSet<>(players).size() != DOUBLES_PLAYERS) {
            throw new BookingRejectedException(Reason.INVALID_PLAYERS,
                    "A doubles booking needs four different players, got " + players);
        }
        requireFutureHold(slot, holdExpiresAt, now);
        return new Booking(id, slot, Kind.DOUBLES, players, priceCents, Objects.requireNonNull(sagaType, "sagaType"),
                BookingStatus.HELD, null, holdExpiresAt, 0);
    }

    /** Rebuilds a booking from storage. Records no events. */
    public static Booking restore(BookingId id, Slot slot, Kind kind, List<PlayerId> players, long priceCents,
                                  String sagaType, BookingStatus status, String failureReason, Instant holdExpiresAt,
                                  long version) {
        return restore(id, slot, kind, players, priceCents, sagaType, status, failureReason, holdExpiresAt, null,
                version);
    }

    /** Rebuilds a booking from storage, rained out at {@code rainedOutAt} if it is RAINED_OUT. Records no events. */
    public static Booking restore(BookingId id, Slot slot, Kind kind, List<PlayerId> players, long priceCents,
                                  String sagaType, BookingStatus status, String failureReason, Instant holdExpiresAt,
                                  Instant rainedOutAt, long version) {
        Booking booking = new Booking(id, slot, kind, players, priceCents, sagaType, status, failureReason,
                holdExpiresAt, version);
        booking.rainedOutAt = rainedOutAt;
        return booking;
    }

    /** Choreographed saga: announce the held doubles booking, so the participants reserve quota and charge. */
    public void requestParticipants(Instant now) {
        requireKind(Kind.DOUBLES, "request participants for");
        requireStatus(BookingStatus.HELD, "request participants for");
        events.add(new DoublesBookingRequested(id, slot, player(), sagaType, holdExpiresAt, priceCents, shares(), now));
    }

    public void confirm(Instant now) {
        requireStatus(BookingStatus.HELD, "confirm");
        if (holdExpired(now)) {
            throw new BookingRejectedException(Reason.HOLD_EXPIRED, "The hold on booking %s expired at %s"
                    .formatted(id, holdExpiresAt));
        }
        status = BookingStatus.CONFIRMED;
        events.add(kind == Kind.SINGLE
                ? new BookingConfirmed(id, slot, player(), now)
                : new DoublesBookingConfirmed(id, slot, player(), players, sagaType, now));
    }

    /** Ends a doubles booking whose saga failed. Failing it again changes nothing. */
    public void fail(String reason, Instant now) {
        requireKind(Kind.DOUBLES, "fail");
        if (status == BookingStatus.FAILED) {
            return;
        }
        requireStatus(BookingStatus.HELD, "fail");
        status = BookingStatus.FAILED;
        failureReason = Objects.requireNonNull(reason, "reason");
        events.add(new DoublesBookingFailed(id, slot, player(), players, sagaType, reason, now));
    }

    public void cancel(Instant now) {
        requireKind(Kind.SINGLE, "cancel");
        if (status == BookingStatus.CANCELLED) {
            throw new BookingRejectedException(Reason.INVALID_STATE, "Booking %s is already cancelled".formatted(id));
        }
        status = BookingStatus.CANCELLED;
        events.add(new BookingCancelled(id, slot, player(), now));
    }

    // ---- Rain (ADR 0013) ---------------------------------------------------------------------------

    /** Rain over the outdoor court: the confirmed booking waits for an indoor court, still paid for. */
    public void rainOut(Instant now) {
        requireStatus(BookingStatus.CONFIRMED, "rain out");
        status = BookingStatus.RAINED_OUT;
        rainedOutAt = now;
        events.add(new BookingRainedOut(id, slot, player(), players, now));
    }

    /** An indoor court is free at the same time: play there. The players keep what they paid. */
    public void moveTo(CourtId indoorCourt, Instant now) {
        requireStatus(BookingStatus.RAINED_OUT, "move");
        CourtId from = slot.court();
        slot = new Slot(indoorCourt, slot.startsAt());
        status = BookingStatus.CONFIRMED;
        rainedOutAt = null;
        events.add(new BookingMovedIndoors(id, slot, player(), players, from, now));
    }

    /** No indoor court in time: cancel, and the participants refund and release the quota. */
    public void cancelRainedOut(Instant now) {
        requireStatus(BookingStatus.RAINED_OUT, "cancel");
        status = BookingStatus.CANCELLED;
        failureReason = RAINED_OUT;
        events.add(kind == Kind.DOUBLES
                ? new DoublesBookingCancelled(id, slot, player(), players, sagaType, RAINED_OUT, now)
                : new BookingCancelled(id, slot, player(), now));
    }

    public static final String RAINED_OUT = "RAINED_OUT";

    public Instant rainedOutAt() {
        return rainedOutAt;
    }

    public boolean holdExpired(Instant now) {
        return !now.isBefore(holdExpiresAt);
    }

    public List<Share> shares() {
        return kind == Kind.DOUBLES ? Share.split(priceCents, players) : List.of();
    }

    /** Returns the events recorded since the last call, so they are published once. */
    public List<BookingEvent> pullEvents() {
        List<BookingEvent> pulled = List.copyOf(events);
        events.clear();
        return pulled;
    }

    private static void requireFutureHold(Slot slot, Instant holdExpiresAt, Instant now) {
        if (!slot.startsAt().isAfter(now)) {
            throw new BookingRejectedException(Reason.SLOT_IN_PAST, "The slot started at " + slot.startsAt());
        }
        if (!holdExpiresAt.isAfter(now)) {
            throw new IllegalArgumentException("a hold must expire in the future");
        }
    }

    private void requireStatus(BookingStatus expected, String action) {
        if (status != expected) {
            throw new BookingRejectedException(Reason.INVALID_STATE,
                    "Cannot %s booking %s: it is %s".formatted(action, id, status));
        }
    }

    private void requireKind(Kind expected, String action) {
        if (kind != expected) {
            throw new BookingRejectedException(Reason.INVALID_STATE,
                    "Cannot %s booking %s: it is a %s booking".formatted(action, id, kind));
        }
    }

    public BookingId id() {
        return id;
    }

    public Slot slot() {
        return slot;
    }

    public Kind kind() {
        return kind;
    }

    /** The player who booked (the first of a doubles booking). */
    public PlayerId player() {
        return players.getFirst();
    }

    public List<PlayerId> players() {
        return players;
    }

    public long priceCents() {
        return priceCents;
    }

    public String sagaType() {
        return sagaType;
    }

    public BookingStatus status() {
        return status;
    }

    public String failureReason() {
        return failureReason;
    }

    public Instant holdExpiresAt() {
        return holdExpiresAt;
    }

    public long version() {
        return version;
    }
}
