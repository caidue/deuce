package io.github.caidue.deuce.tournament.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tournament")
class TournamentEntity {

    @Id
    UUID id;

    @Column(nullable = false)
    String name;

    @Column(name = "starts_at", nullable = false)
    Instant startsAt;

    @Column(name = "draw_size", nullable = false)
    int drawSize;

    @Column(name = "entries_close_at", nullable = false)
    Instant entriesCloseAt;

    @Column(name = "next_sequence", nullable = false)
    long nextSequence;
}
