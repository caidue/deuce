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
    /**
     * A lesson can be cancelled free of charge until this long before it starts (ADR 0021); later, until it starts, the
     * club keeps its court fee (ADR 0022).
     */
    public static final Duration CANCELLATION_DEADLINE = Duration.ofHours(24);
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
    private Instant cancelledAt;
    private long cancellationFeeCents;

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
        return restore(id, coachId, playerId, courtId, startsAt, priceCents, courtFeeCents, status, bookingId,
                failureReason, null);
    }

    public static Lesson restore(UUID id, String coachId, String playerId, String courtId, Instant startsAt,
                                 long priceCents, long courtFeeCents, LessonStatus status, UUID bookingId,
                                 String failureReason, Instant cancelledAt) {
        return restore(id, coachId, playerId, courtId, startsAt, priceCents, courtFeeCents, status, bookingId,
                failureReason, cancelledAt, 0);
    }

    public static Lesson restore(UUID id, String coachId, String playerId, String courtId, Instant startsAt,
                                 long priceCents, long courtFeeCents, LessonStatus status, UUID bookingId,
                                 String failureReason, Instant cancelledAt, long cancellationFeeCents) {
        Lesson lesson = new Lesson(id, coachId, playerId, courtId, startsAt, priceCents, courtFeeCents, status,
                bookingId, failureReason);
        lesson.cancelledAt = cancelledAt;
        lesson.cancellationFeeCents = cancellationFeeCents;
        return lesson;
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

    /**
     * The pivot of the cancellation saga (ADR 0021): the only step of it that may say no. A settled lesson, before it
     * starts; at least 24 hours ahead it is free, later the club keeps its court fee (ADR 0022). Afterwards the court,
     * the refund and the payouts are only retried. Returns whether this call cancelled it; cancelling a cancelled
     * lesson again is fine and keeps the fee it was cancelled with.
     */
    public boolean cancel(Instant now) {
        if (status == LessonStatus.CANCELLED || status == LessonStatus.REFUNDED) {
            return false;
        }
        if (status != LessonStatus.SETTLED) {
            throw new LessonRefused(LessonRefused.Reason.LESSON_NOT_SETTLED,
                    "Lesson " + id + " is " + status + "; only a settled lesson can be cancelled");
        }
        if (!now.isBefore(startsAt)) {
            throw new LessonRefused(LessonRefused.Reason.CANCELLATION_TOO_LATE, "Lesson " + id + " has started");
        }
        cancellationFeeCents = now.isAfter(startsAt.minus(CANCELLATION_DEADLINE)) ? courtFeeCents : 0;
        status = LessonStatus.CANCELLED;
        cancelledAt = now;
        return true;
    }

    /** What the player gets back: the price, less the court fee for a late cancellation (ADR 0022). */
    public long refundCents() {
        return priceCents - cancellationFeeCents;
    }

    /**
     * The payouts a cancellation takes back: both when it is free; when it is late, only the coach's, because the club
     * keeps its court fee. What is taken back always equals what is refunded.
     */
    public List<PayoutDue> payoutsToTakeBack() {
        return payouts().stream().filter(p -> cancellationFeeCents == 0 || !CLUB.equals(p.payee())).toList();
    }

    public long cancellationFeeCents() {
        return cancellationFeeCents;
    }

    /** All money went back: the player is refunded, coach and club gave their payouts back. */
    public void refunded() {
        if (status == LessonStatus.REFUNDED) {
            return;
        }
        requireStatus(LessonStatus.CANCELLED);
        status = LessonStatus.REFUNDED;
    }

    public Instant cancelledAt() {
        return cancelledAt;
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
