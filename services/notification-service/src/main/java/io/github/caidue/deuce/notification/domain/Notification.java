package io.github.caidue.deuce.notification.domain;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** A message to a player. Sending is simulated. */
public record Notification(UUID id, String playerId, UUID bookingId, Kind kind, String text, Instant createdAt) {

    public enum Kind {
        COURT_HELD,
        RAINED_OUT,
        MOVED_INDOORS,
        CANCELLED
    }

    /** All courts are in one club, so messages use the club's local time. */
    static final ZoneId CLUB_TIME = ZoneId.of("Europe/Berlin");
    private static final DateTimeFormatter DAY_AND_TIME = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    public Notification {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(bookingId, "bookingId");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(createdAt, "createdAt");
    }

    public static Notification courtHeld(
            String playerId, UUID bookingId, String courtId, Instant startsAt, Instant holdExpiresAt, Instant now) {
        String text = "%s is held for you on %s. Confirm by %s to keep it.".formatted(
                courtId, DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)), TIME.format(holdExpiresAt.atZone(CLUB_TIME)));
        return new Notification(UUID.randomUUID(), playerId, bookingId, Kind.COURT_HELD, text, now);
    }

    /** Rain hit an outdoor booking; the player waits for an indoor court (ADR 0013). */
    public static Notification rainedOut(String playerId, UUID bookingId, String courtId, Instant startsAt, Instant now) {
        String text = "Rain on %s on %s. You are on the waitlist for an indoor court; if none frees up, the booking is cancelled and refunded."
                .formatted(courtId, DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)));
        return new Notification(UUID.randomUUID(), playerId, bookingId, Kind.RAINED_OUT, text, now);
    }

    public static Notification movedIndoors(
            String playerId, UUID bookingId, String fromCourtId, String courtId, Instant startsAt, Instant now) {
        String text = "Good news: your game on %s moved from %s to %s because of the rain."
                .formatted(DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)), fromCourtId, courtId);
        return new Notification(UUID.randomUUID(), playerId, bookingId, Kind.MOVED_INDOORS, text, now);
    }

    /** A cancelled booking; {@code rainedOut} adds that the money and the quota come back. */
    public static Notification cancelled(
            String playerId, UUID bookingId, String courtId, Instant startsAt, boolean rainedOut, Instant now) {
        String text = "Your booking of %s on %s is cancelled.%s".formatted(courtId,
                DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)),
                rainedOut ? " No indoor court freed up in time; your share is refunded." : "");
        return new Notification(UUID.randomUUID(), playerId, bookingId, Kind.CANCELLED, text, now);
    }
}
