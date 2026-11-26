package io.github.caidue.deuce.booking.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalTime;

/** Write-side view of a court: only what booking rules need. Courts are seeded by Flyway. */
@Entity
@Table(name = "court")
class CourtEntity {

    @Id
    String id;

    @Column(name = "opens_at", nullable = false)
    LocalTime opensAt;

    @Column(name = "closes_at", nullable = false)
    LocalTime closesAt;

    @Column(name = "time_zone", nullable = false)
    String timeZone;

    @Column(name = "price_cents", nullable = false)
    long priceCents;

    @Column(nullable = false)
    boolean indoor;
}
