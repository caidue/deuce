package io.github.caidue.deuce.coaching.domain;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A one-hour lesson (ADR 0018). It keeps the price it was booked at, so a later price change does not alter what
 * the player paid or what coach and club get. Every transition is idempotent: the saga's steps are retried.
 */
public final class Lesson {

    public static final Duration LENGTH = Duration.ofHours(1);
    public static final String CLUB = "club";

    private final UUID id;
    private final String coachId;
    private final String playerId;
    private final String courtId;
    private final Instant startsAt;
    private final long priceCents;
    private final long courtFeeCents;
    private LessonStatus status;
    private UUID bookingId;
    private String failureReason;

    private Lesson(UUID id, String coachId, String playerId, String courtId, Instant startsAt, long priceCents,
                   long courtFeeCents, LessonStatus status, UUID bookingId, String failureReason) {
        this.id = Objects.requireNonNull(id, "id");
        this.coachId = Objects.requireNonNull(coachId, "coachId");
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.courtId = Objects.requireNonNull(courtId, "courtId");
        this.startsAt = Objects.requireNonNull(startsAt, "startsAt");
        this.priceCents = priceCents;
        this.courtFeeCents = courtFeeCents;
        this.status = Objects.requireNonNull(status, "status");
        this.bookingId = bookingId;
        this.failureReason = failureReason;
    }

    /** The coach's hour is taken from now on; the saga does the rest. */
    public static Lesson request(UUID id, Coach coach, String playerId, String courtId, Instant startsAt, Instant now) {
        if (playerId == null || playerId.isBlank() || courtId == null || courtId.isBlank()) {
            throw new IllegalArgumentException("a lesson needs a player and a court");
        }
        if (!startsAt.isAfter(now)) {
            throw new IllegalArgumentException("a lesson starts in the future");
        }
        return new Lesson(id, coach.id(), playerId, courtId, startsAt, coach.lessonPriceCents(), coach.courtFeeCents(),
                LessonStatus.PENDING, null, null);
    }

    public static Lesson restore(UUID id, String coachId, String playerId, String courtId, Instant startsAt,
                                 long priceCents, long courtFeeCents, LessonStatus status, UUID bookingId,
                                 String failureReason) {
        return new Lesson(id, coachId, playerId, courtId, startsAt, priceCents, courtFeeCents, status, bookingId,
                failureReason);
    }

    /**
     * The id of the lesson's court booking at booking-service, derived from the lesson: a retried hold names the same
     * booking and gets the same hold back instead of finding the court held (ADR 0020).
     */
    public UUID courtBookingId() {
        return UUID.nameUUIDFromBytes(("court-of-lesson:" + id).getBytes(StandardCharsets.UTF_8));
    }

    /** Coach and club split the price: the club the court fee, the coach the rest. They add up to the price. */
    public List<PayoutDue> payouts() {
        return List.of(new PayoutDue("coach:" + coachId, priceCents - courtFeeCents), new PayoutDue(CLUB, courtFeeCents));
    }

    public void courtHeld(UUID booking) {
        requireStatus(LessonStatus.PENDING);
        if (bookingId != null && !bookingId.equals(booking)) {
            throw new IllegalStateException("lesson " + id + " already holds booking " + bookingId);
        }
        bookingId = Objects.requireNonNull(booking, "booking");
    }

    /** The player has paid: past the pivot, the lesson can no longer fail. */
    public void booked() {
        if (status == LessonStatus.BOOKED || status == LessonStatus.SETTLED) {
            return;
        }
        requireStatus(LessonStatus.PENDING);
        status = LessonStatus.BOOKED;
    }

    public void settled() {
        if (status == LessonStatus.SETTLED) {
            return;
        }
        requireStatus(LessonStatus.BOOKED);
        status = LessonStatus.SETTLED;
    }

    /** Before the pivot only; frees the coach's hour. */
    public void failed(String reason) {
        if (status == LessonStatus.FAILED) {
            return;
        }
        requireStatus(LessonStatus.PENDING);
        status = LessonStatus.FAILED;
        failureReason = Objects.requireNonNull(reason, "reason");
    }

    private void requireStatus(LessonStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("lesson " + id + " is " + status + ", not " + expected);
        }
    }

    public UUID id() {
        return id;
    }

    public String coachId() {
        return coachId;
    }

    public String playerId() {
        return playerId;
    }

    public String courtId() {
        return courtId;
    }

    public Instant startsAt() {
        return startsAt;
    }

    public long priceCents() {
        return priceCents;
    }

    public long courtFeeCents() {
        return courtFeeCents;
    }

    public LessonStatus status() {
        return status;
    }

    public UUID bookingId() {
        return bookingId;
    }

    public String failureReason() {
        return failureReason;
    }
}
