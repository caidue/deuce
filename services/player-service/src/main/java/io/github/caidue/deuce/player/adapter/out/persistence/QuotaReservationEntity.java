package io.github.caidue.deuce.player.adapter.out.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "quota_reservation")
class QuotaReservationEntity {

    @Id
    @Column(name = "booking_id")
    UUID bookingId;

    @Column(name = "slot_ends_at", nullable = false)
    Instant slotEndsAt;

    @Column(nullable = false)
    String status;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "quota_reservation_player", joinColumns = @JoinColumn(name = "booking_id"))
    @OrderColumn(name = "position")
    @Column(name = "player_id", nullable = false)
    List<String> playerIds = new ArrayList<>();
}
