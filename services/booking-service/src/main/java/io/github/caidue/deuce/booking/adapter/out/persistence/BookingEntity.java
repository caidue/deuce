package io.github.caidue.deuce.booking.adapter.out.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "booking")
class BookingEntity {

    @Id
    UUID id;

    @Column(name = "court_id", nullable = false)
    String courtId;

    @Column(nullable = false)
    String kind;

    /** The player who booked; all players are in booking_player. */
    @Column(name = "player_id", nullable = false)
    String playerId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "booking_player", joinColumns = @JoinColumn(name = "booking_id"))
    @OrderColumn(name = "position")
    @Column(name = "player_id", nullable = false)
    List<String> players = new ArrayList<>();

    @Column(name = "price_cents")
    Long priceCents;

    @Column(name = "saga_type")
    String sagaType;

    @Column(name = "failure_reason")
    String failureReason;

    @Column(name = "starts_at", nullable = false)
    Instant startsAt;

    @Column(nullable = false)
    String status;

    @Column(name = "rained_out_at")
    Instant rainedOutAt;

    @Column(name = "hold_expires_at", nullable = false)
    Instant holdExpiresAt;

    @Version
    long version;
}
