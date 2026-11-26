package io.github.caidue.deuce.tournament.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "entry")
class EntryEntity {

    @Id
    UUID id;

    @Column(name = "tournament_id", nullable = false)
    UUID tournamentId;

    @Column(name = "player_id", nullable = false)
    String playerId;

    @Column(nullable = false)
    int rating;

    @Column(nullable = false)
    long sequence;

    @Column(name = "entered_at", nullable = false)
    Instant enteredAt;

    @Column(name = "withdrawn_at")
    Instant withdrawnAt;
}
