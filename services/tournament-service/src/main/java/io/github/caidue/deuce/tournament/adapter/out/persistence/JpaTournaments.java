package io.github.caidue.deuce.tournament.adapter.out.persistence;

import io.github.caidue.deuce.tournament.application.command.port.Tournaments;
import io.github.caidue.deuce.tournament.domain.Entry;
import io.github.caidue.deuce.tournament.domain.Tournament;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
class JpaTournaments implements Tournaments {

    private final EntityManager entityManager;

    JpaTournaments(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public void add(Tournament tournament) {
        TournamentEntity entity = new TournamentEntity();
        entity.id = tournament.id();
        entity.name = tournament.name();
        entity.startsAt = tournament.startsAt();
        entity.drawSize = tournament.drawSize();
        entity.entriesCloseAt = tournament.entriesCloseAt();
        entity.nextSequence = tournament.nextSequence();
        entityManager.persist(entity);
    }

    @Override
    public Optional<Tournament> lock(UUID tournamentId) {
        TournamentEntity tournament = entityManager.find(TournamentEntity.class, tournamentId,
                LockModeType.PESSIMISTIC_WRITE);
        if (tournament == null) {
            return Optional.empty();
        }
        List<Entry> active = entityManager.createQuery("""
                        select e from EntryEntity e where e.tournamentId = :tournament and e.withdrawnAt is null
                        """, EntryEntity.class)
                .setParameter("tournament", tournamentId)
                .getResultStream()
                .map(e -> new Entry(e.playerId, e.rating, e.sequence))
                .toList();
        return Optional.of(Tournament.restore(tournament.id, tournament.name, tournament.startsAt, tournament.drawSize,
                tournament.entriesCloseAt, tournament.nextSequence, active));
    }

    @Override
    public void entered(Tournament tournament, Entry entry, Instant at) {
        EntryEntity entity = new EntryEntity();
        entity.id = UUID.randomUUID();
        entity.tournamentId = tournament.id();
        entity.playerId = entry.playerId();
        entity.rating = entry.rating();
        entity.sequence = entry.sequence();
        entity.enteredAt = at;
        entityManager.persist(entity);
        entityManager.find(TournamentEntity.class, tournament.id()).nextSequence = tournament.nextSequence();
    }

    @Override
    public void withdrew(UUID tournamentId, String playerId, Instant at) {
        entityManager.createQuery("""
                        update EntryEntity e set e.withdrawnAt = :at
                        where e.tournamentId = :tournament and e.playerId = :player and e.withdrawnAt is null
                        """)
                .setParameter("at", at)
                .setParameter("tournament", tournamentId)
                .setParameter("player", playerId)
                .executeUpdate();
    }
}
