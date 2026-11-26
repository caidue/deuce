package io.github.caidue.deuce.coaching.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lesson")
class LessonEntity {

    @Id
    UUID id;

    @Column(name = "coach_id", nullable = false)
    String coachId;

    @Column(name = "player_id", nullable = false)
    String playerId;

    @Column(name = "court_id", nullable = false)
    String courtId;

    @Column(name = "starts_at", nullable = false)
    Instant startsAt;

    @Column(name = "price_cents", nullable = false)
    long priceCents;

    @Column(name = "court_fee_cents", nullable = false)
    long courtFeeCents;

    @Column(nullable = false)
    String status;

    @Column(name = "booking_id")
    UUID bookingId;

    @Column(name = "failure_reason")
    String failureReason;

    @Column(name = "created_at", nullable = false)
    Instant createdAt;

    @Column(name = "cancelled_at")
    Instant cancelledAt;

    @Column(name = "cancellation_fee_cents", nullable = false)
    long cancellationFeeCents;
}
