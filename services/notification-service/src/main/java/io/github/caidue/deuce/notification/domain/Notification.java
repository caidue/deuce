package io.github.caidue.deuce.notification.domain;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** A message to a player about a booking or a tournament (exactly one of the two). Sending is simulated. */
public record Notification(UUID id, String playerId, UUID bookingId, UUID tournamentId, Kind kind, String text,
                           Instant createdAt) {

    public enum Kind {
        COURT_HELD,
        RAINED_OUT,
        MOVED_INDOORS,
        CANCELLED,
        TOURNAMENT_ENTRY
    }

    /** All courts are in one club, so messages use the club's local time. */
    static final ZoneId CLUB_TIME = ZoneId.of("Europe/Berlin");
    private static final DateTimeFormatter DAY_AND_TIME = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    public Notification {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(playerId, "playerId");
        if ((bookingId == null) == (tournamentId == null)) {
            throw new IllegalArgumentException("a notification is about a booking or a tournament");
        }
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(createdAt, "createdAt");
    }

    public static Notification courtHeld(
            String playerId, UUID bookingId, String courtId, Instant startsAt, Instant holdExpiresAt, Instant now) {
        String text = "%s is held for you on %s. Confirm by %s to keep it.".formatted(
                courtId, DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)), TIME.format(holdExpiresAt.atZone(CLUB_TIME)));
        return new Notification(UUID.randomUUID(), playerId, bookingId, null, Kind.COURT_HELD, text, now);
    }

    /** Rain hit an outdoor booking; the player waits for an indoor court (ADR 0013). */
    public static Notification rainedOut(String playerId, UUID bookingId, String courtId, Instant startsAt, Instant now) {
        String text = "Rain on %s on %s. You are on the waitlist for an indoor court; if none frees up, the booking is cancelled and refunded."
                .formatted(courtId, DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)));
        return new Notification(UUID.randomUUID(), playerId, bookingId, null, Kind.RAINED_OUT, text, now);
    }

    public static Notification movedIndoors(
            String playerId, UUID bookingId, String fromCourtId, String courtId, Instant startsAt, Instant now) {
        String text = "Good news: your game on %s moved from %s to %s because of the rain."
                .formatted(DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)), fromCourtId, courtId);
        return new Notification(UUID.randomUUID(), playerId, bookingId, null, Kind.MOVED_INDOORS, text, now);
    }

    /** A cancelled booking; {@code rainedOut} adds that the money and the quota come back. */
    public static Notification cancelled(
            String playerId, UUID bookingId, String courtId, Instant startsAt, boolean rainedOut, Instant now) {
        String text = "Your booking of %s on %s is cancelled.%s".formatted(courtId,
                DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)),
                rainedOut ? " No indoor court freed up in time; your share is refunded." : "");
        return new Notification(UUID.randomUUID(), playerId, bookingId, null, Kind.CANCELLED, text, now);
    }

    /** A player's place on a tournament's entry list changed (ADR 0017). */
    public static Notification tournamentEntry(String playerId, UUID tournamentId, String tournamentName,
                                               TournamentEntry entry, Integer position, Instant now) {
        String text = switch (entry) {
            case ENTERED_DRAW -> "You are in the draw of %s (rank %d).".formatted(tournamentName, position);
            case ENTERED_WAITLIST -> "The draw of %s is full: you are number %d on the waitlist.".formatted(tournamentName, position);
            case MOVED_TO_WAITLIST -> "A stronger player entered %s: you are now number %d on the waitlist.".formatted(tournamentName, position);
            case MOVED_INTO_DRAW -> "A place opened in %s: you are in the draw (rank %d).".formatted(tournamentName, position);
            case WITHDRAWN -> "You withdrew from %s.".formatted(tournamentName);
        };
        return new Notification(UUID.randomUUID(), playerId, null, tournamentId, Kind.TOURNAMENT_ENTRY, text, now);
    }

    public enum TournamentEntry {
        ENTERED_DRAW,
        ENTERED_WAITLIST,
        MOVED_TO_WAITLIST,
        MOVED_INTO_DRAW,
        WITHDRAWN
    }
}
