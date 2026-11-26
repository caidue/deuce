package io.github.caidue.deuce.notification.domain;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

/** A message to a player about a booking, a tournament or a lesson (exactly one of them). Sending is simulated. */
public record Notification(UUID id, String playerId, UUID bookingId, UUID tournamentId, UUID lessonId, Kind kind,
                           String text, Instant createdAt) {

    public enum Kind {
        COURT_HELD,
        RAINED_OUT,
        MOVED_INDOORS,
        CANCELLED,
        TOURNAMENT_ENTRY,
        LESSON_BOOKED,
        LESSON_FAILED,
        LESSON_CANCELLED
    }

    /** All courts are in one club, so messages use the club's local time. */
    static final ZoneId CLUB_TIME = ZoneId.of("Europe/Berlin");
    private static final DateTimeFormatter DAY_AND_TIME = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    public Notification {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(playerId, "playerId");
        if (Stream.of(bookingId, tournamentId, lessonId).filter(Objects::nonNull).count() != 1) {
            throw new IllegalArgumentException("a notification is about one booking, tournament or lesson");
        }
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(createdAt, "createdAt");
    }

    public static Notification courtHeld(
            String playerId, UUID bookingId, String courtId, Instant startsAt, Instant holdExpiresAt, Instant now) {
        String text = "%s is held for you on %s. Confirm by %s to keep it.".formatted(
                courtId, DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)), TIME.format(holdExpiresAt.atZone(CLUB_TIME)));
        return new Notification(UUID.randomUUID(), playerId, bookingId, null, null, Kind.COURT_HELD, text, now);
    }

    /** Rain hit an outdoor booking; the player waits for an indoor court (ADR 0013). */
    public static Notification rainedOut(String playerId, UUID bookingId, String courtId, Instant startsAt, Instant now) {
        String text = "Rain on %s on %s. You are on the waitlist for an indoor court; if none frees up, the booking is cancelled and refunded."
                .formatted(courtId, DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)));
        return new Notification(UUID.randomUUID(), playerId, bookingId, null, null, Kind.RAINED_OUT, text, now);
    }

    public static Notification movedIndoors(
            String playerId, UUID bookingId, String fromCourtId, String courtId, Instant startsAt, Instant now) {
        String text = "Good news: your game on %s moved from %s to %s because of the rain."
                .formatted(DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)), fromCourtId, courtId);
        return new Notification(UUID.randomUUID(), playerId, bookingId, null, null, Kind.MOVED_INDOORS, text, now);
    }

    /** A cancelled booking; {@code rainedOut} adds that the money and the quota come back. */
    public static Notification cancelled(
            String playerId, UUID bookingId, String courtId, Instant startsAt, boolean rainedOut, Instant now) {
        String text = "Your booking of %s on %s is cancelled.%s".formatted(courtId,
                DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)),
                rainedOut ? " No indoor court freed up in time; your share is refunded." : "");
        return new Notification(UUID.randomUUID(), playerId, bookingId, null, null, Kind.CANCELLED, text, now);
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
        return new Notification(UUID.randomUUID(), playerId, null, tournamentId, null, Kind.TOURNAMENT_ENTRY, text, now);
    }

    public enum TournamentEntry {
        ENTERED_DRAW,
        ENTERED_WAITLIST,
        MOVED_TO_WAITLIST,
        MOVED_INTO_DRAW,
        WITHDRAWN
    }

    /** The lesson passed its pivot (ADR 0018, ADR 0020): booked and paid. */
    public static Notification lessonBooked(String playerId, UUID lessonId, String coachName, String courtId,
                                            Instant startsAt, long priceCents, Instant now) {
        String text = "Your lesson with %s on %s on %s is booked. %s were charged.".formatted(coachName,
                DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)), courtId, euros(priceCents));
        return new Notification(UUID.randomUUID(), playerId, null, null, lessonId, Kind.LESSON_BOOKED, text, now);
    }

    /** The lesson failed before its pivot: nothing was charged. */
    public static Notification lessonFailed(String playerId, UUID lessonId, String coachName, Instant startsAt,
                                            String reason, Instant now) {
        String why = switch (reason) {
            case "PAYMENT_DECLINED" -> "your payment was declined";
            case "SLOT_BOOKED", "SLOT_HELD" -> "the court was taken";
            case "HOLD_EXPIRED" -> "the court's hold ran out";
            case "RAINING" -> "it rains on the outdoor courts";
            default -> reason.replace('_', ' ').toLowerCase(Locale.ENGLISH);
        };
        String text = "Your lesson with %s on %s could not be booked: %s. Nothing was charged.".formatted(coachName,
                DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)), why);
        return new Notification(UUID.randomUUID(), playerId, null, null, lessonId, Kind.LESSON_FAILED, text, now);
    }

    /** The player cancelled a lesson (ADR 0021): the money comes back, less the court fee if late (ADR 0022). */
    public static Notification lessonCancelled(String playerId, UUID lessonId, String coachName, Instant startsAt,
                                               long refundCents, long feeCents, Instant now) {
        String fee = feeCents > 0
                ? " Cancelled within 24 hours, so the club keeps its court fee of %s.".formatted(euros(feeCents)) : "";
        String text = "Your lesson with %s on %s is cancelled. %s will be refunded.%s".formatted(coachName,
                DAY_AND_TIME.format(startsAt.atZone(CLUB_TIME)), euros(refundCents), fee);
        return new Notification(UUID.randomUUID(), playerId, null, null, lessonId, Kind.LESSON_CANCELLED, text, now);
    }

    private static String euros(long cents) {
        return "%d.%02d EUR".formatted(cents / 100, cents % 100);
    }
}
