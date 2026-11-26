package io.github.caidue.deuce.tournament.adapter.out.redis;

import io.github.caidue.deuce.tournament.application.query.port.RankedEntryListReadModel;
import io.github.caidue.deuce.tournament.application.query.view.EntryListView;
import io.github.caidue.deuce.tournament.application.query.view.EntryView;
import io.github.caidue.deuce.tournament.application.query.view.RankedEntryView;
import io.github.caidue.deuce.tournament.application.query.view.TournamentView;
import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.redis.datasource.hash.HashCommands;
import io.quarkus.redis.datasource.sortedset.SortedSetCommands;
import io.quarkus.redis.datasource.sortedset.ZRangeArgs;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.UUID;
import org.jboss.logging.Logger;

/** Reads the ranked lists RedisEntryLists writes. Any Redis failure is a miss: the database answers instead. */
@ApplicationScoped
class RedisRankedEntryListReadModel implements RankedEntryListReadModel {

    private static final Logger LOG = Logger.getLogger(RedisRankedEntryListReadModel.class);

    private final SortedSetCommands<String, String> lists;
    private final HashCommands<String, String, String> tournaments;

    RedisRankedEntryListReadModel(RedisDataSource redis) {
        this.lists = redis.sortedSet(String.class);
        this.tournaments = redis.hash(String.class);
    }

    @Override
    public Optional<EntryListView> entryList(UUID tournamentId) {
        try {
            Map<String, String> meta = tournaments.hgetall(RedisKeys.tournament(tournamentId));
            if (meta.isEmpty()) {
                return Optional.empty();
            }
            List<RankedEntryView> ranked = lists
                    .zrangeWithScores(RedisKeys.entries(tournamentId), 0, -1, new ZRangeArgs().rev())
                    .stream()
                    .map(entry -> new RankedEntryView(entry.value(), RedisKeys.rating(entry.score())))
                    .toList();
            TournamentView tournament = new TournamentView(tournamentId, meta.get("name"),
                    Instant.parse(meta.get("startsAt")), Integer.parseInt(meta.get("drawSize")),
                    Instant.parse(meta.get("entriesCloseAt")), ranked.size());
            return Optional.of(EntryListView.of(tournament, ranked));
        } catch (RuntimeException e) {
            LOG.debugf("Entry list of %s not in Redis: %s", tournamentId, e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public Optional<EntryView> entry(UUID tournamentId, String playerId) {
        try {
            String drawSize = tournaments.hget(RedisKeys.tournament(tournamentId), "drawSize");
            if (drawSize == null) {
                return Optional.empty();
            }
            OptionalLong rank = lists.zrevrank(RedisKeys.entries(tournamentId), playerId);
            OptionalDouble score = lists.zscore(RedisKeys.entries(tournamentId), playerId);
            if (rank.isEmpty() || score.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(EntryView.ranked(playerId, RedisKeys.rating(score.getAsDouble()),
                    (int) rank.getAsLong() + 1, Integer.parseInt(drawSize)));
        } catch (RuntimeException e) {
            LOG.debugf("Entry of %s in %s not in Redis: %s", playerId, tournamentId, e.getMessage());
            return Optional.empty();
        }
    }
}
