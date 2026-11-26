package io.github.caidue.deuce.player.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "player")
class PlayerEntity {

    @Id
    String id;

    @Column(nullable = false)
    String name;

    @Column(nullable = false)
    String membership;

    @Column(nullable = false)
    int rating;
}
