package io.github.caidue.deuce.tournament.adapter.out.redis;

import io.github.caidue.deuce.tournament.application.command.port.EntryLists;
import io.github.caidue.deuce.tournament.domain.Entry;
import io.github.caidue.deuce.tournament.domain.Tournament;
import io.quarkus.redis.datasource.RedisDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.jboss.logging.Logger;

/**
 * Rewrites a tournament's whole list in one Redis transaction (MULTI/EXEC). The caller holds the tournament's row
 * lock, so writes of one tournament arrive in order and the last one is the latest state. A Redis failure fails the
 * command: the list never silently falls behind. If the database transaction rolls back after the write, the list
 * is dropped, so reads fall back to the database until the next change rewrites it.
 */
@ApplicationScoped
class RedisEntryLists implements EntryLists {

    private static final Logger LOG = Logger.getLogger(RedisEntryLists.class);

    private final RedisDataSource redis;
    private final TransactionSynchronizationRegistry transactions;

    RedisEntryLists(RedisDataSource redis, TransactionSynchronizationRegistry transactions) {
        this.redis = redis;
        this.transactions = transactions;
    }

    @Override
    public void replace(Tournament tournament) {
        UUID id = tournament.id();
        Map<String, Double> scores = new LinkedHashMap<>();
        for (Entry entry : tournament.entries().ranked()) {
            scores.put(entry.playerId(), RedisKeys.score(entry.rating(), entry.sequence()));
        }
        Map<String, String> meta = Map.of(
                "name", tournament.name(),
                "startsAt", tournament.startsAt().toString(),
                "drawSize", String.valueOf(tournament.drawSize()),
                "entriesCloseAt", tournament.entriesCloseAt().toString());
        redis.withTransaction(tx -> {
            tx.key(String.class).del(RedisKeys.tournament(id), RedisKeys.entries(id));
            if (!scores.isEmpty()) {
                tx.sortedSet(String.class).zadd(RedisKeys.entries(id), scores);
            }
            tx.hash(String.class).hset(RedisKeys.tournament(id), meta);
        });
        transactions.registerInterposedSynchronization(new Synchronization() {
            @Override
            public void beforeCompletion() {
            }

            @Override
            public void afterCompletion(int status) {
                if (status != Status.STATUS_COMMITTED) {
                    drop(id);
                }
            }
        });
    }

    private void drop(UUID id) {
        try {
            redis.key(String.class).del(RedisKeys.tournament(id), RedisKeys.entries(id));
        } catch (RuntimeException e) {
            LOG.warnf("Could not drop the entry list of %s after a rollback: %s", id, e.getMessage());
        }
    }
}
