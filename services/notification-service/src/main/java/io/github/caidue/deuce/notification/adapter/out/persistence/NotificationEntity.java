package io.github.caidue.deuce.notification.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification")
class NotificationEntity {

    @Id
    UUID id;

    @Column(name = "player_id", nullable = false)
    String playerId;

    @Column(name = "booking_id", nullable = false)
    UUID bookingId;

    @Column(nullable = false)
    String kind;

    @Column(nullable = false)
    String text;

    @Column(name = "created_at", nullable = false)
    Instant createdAt;
}
