package io.github.caidue.deuce.booking.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "booking")
class BookingEntity {

    @Id
    UUID id;

    @Column(name = "court_id", nullable = false)
    String courtId;

    @Column(name = "player_id", nullable = false)
    String playerId;

    @Column(name = "starts_at", nullable = false)
    Instant startsAt;

    @Column(nullable = false)
    String status;

    @Column(name = "hold_expires_at", nullable = false)
    Instant holdExpiresAt;

    @Version
    long version;
}
