package io.github.caidue.deuce.coaching.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "coach")
class CoachEntity {

    @Id
    String id;

    @Column(nullable = false)
    String name;

    @Column(name = "lesson_price_cents", nullable = false)
    long lessonPriceCents;

    @Column(name = "court_fee_cents", nullable = false)
    long courtFeeCents;
}
