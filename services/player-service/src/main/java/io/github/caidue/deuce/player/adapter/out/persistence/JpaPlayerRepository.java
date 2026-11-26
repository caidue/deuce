package io.github.caidue.deuce.player.adapter.out.persistence;

import io.github.caidue.deuce.player.application.command.port.PlayerRepository;
import io.github.caidue.deuce.player.domain.Membership;
import io.github.caidue.deuce.player.domain.Player;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

@ApplicationScoped
class JpaPlayerRepository implements PlayerRepository {

    private final EntityManager entityManager;

    JpaPlayerRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Map<String, Player> lockForQuota(Collection<String> playerIds, Instant now) {
        // Locked in id order, so two bookings with overlapping players cannot deadlock.
        List<PlayerEntity> locked = entityManager
                .createQuery("select p from PlayerEntity p where p.id in :ids order by p.id", PlayerEntity.class)
                .setParameter("ids", playerIds)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        Map<String, Player> players = new LinkedHashMap<>();
        for (PlayerEntity player : locked) {
            long open = entityManager.createQuery("""
                            select count(r) from QuotaReservationEntity r join r.playerIds p
                            where p = :player and r.status = 'ACTIVE' and r.slotEndsAt > :now
                            """, Long.class)   // same rule as QuotaReservation.counts
                    .setParameter("player", player.id)
                    .setParameter("now", now)
                    .getSingleResult();
            players.put(player.id, new Player(player.id, player.name, Membership.valueOf(player.membership), (int) open));
        }
        return players;
    }

    @Override
    public void register(String playerId, String name, Membership membership, OptionalInt rating) {
        PlayerEntity player = entityManager.find(PlayerEntity.class, playerId);
        boolean isNew = player == null;
        if (isNew) {
            player = new PlayerEntity();
            player.id = playerId;
            player.rating = DEFAULT_RATING;
        }
        player.name = name;
        player.membership = membership.name();
        if (rating.isPresent()) {
            player.rating = rating.getAsInt();
        }
        if (isNew) {
            entityManager.persist(player);
        }
    }
}
