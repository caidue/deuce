package io.github.caidue.deuce.booking.adapter.out.redis;

import io.github.caidue.deuce.booking.application.command.port.IndoorWaitlist;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.redis.datasource.sortedset.SortedSetCommands;
import io.quarkus.redis.datasource.set.SetCommands;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The indoor waitlist in Redis (ADR 0013): one sorted set per start time ({@code waitlist:indoor:<epoch second>},
 * score = when the booking was made, member = booking id), and a set of the start times that have a queue.
 * {@code ZADD NX} keeps the first place on a second join.
 */
@ApplicationScoped
class RedisIndoorWaitlist implements IndoorWaitlist {

    private static final String START_TIMES = "waitlist:indoor";

    private final SortedSetCommands<String, String> queues;
    private final SetCommands<String, String> startTimes;

    RedisIndoorWaitlist(RedisDataSource redis) {
        this.queues = redis.sortedSet(String.class);
        this.startTimes = redis.set(String.class);
    }

    @Override
    public void join(Instant startsAt, BookingId booking, Instant bookedAt) {
        queues.zadd(key(startsAt), new io.quarkus.redis.datasource.sortedset.ZAddArgs().nx(),
                bookedAt.toEpochMilli(), booking.value().toString());
        startTimes.sadd(START_TIMES, String.valueOf(startsAt.getEpochSecond()));
    }

    @Override
    public Optional<BookingId> first(Instant startsAt) {
        List<String> first = queues.zrange(key(startsAt), 0, 0);
        return first.isEmpty() ? Optional.empty() : Optional.of(new BookingId(UUID.fromString(first.getFirst())));
    }

    @Override
    public void leave(Instant startsAt, BookingId booking) {
        queues.zrem(key(startsAt), booking.value().toString());
        if (queues.zcard(key(startsAt)) == 0) {
            startTimes.srem(START_TIMES, String.valueOf(startsAt.getEpochSecond()));
        }
    }

    @Override
    public List<Instant> startTimes() {
        return startTimes.smembers(START_TIMES).stream().map(s -> Instant.ofEpochSecond(Long.parseLong(s))).sorted()
                .toList();
    }

    private static String key(Instant startsAt) {
        return START_TIMES + ":" + startsAt.getEpochSecond();
    }
}
