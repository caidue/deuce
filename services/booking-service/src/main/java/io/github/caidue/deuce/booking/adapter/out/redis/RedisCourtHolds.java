package io.github.caidue.deuce.booking.adapter.out.redis;

import io.github.caidue.deuce.booking.application.command.port.CourtHolds;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.Slot;
import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.redis.datasource.value.SetArgs;
import io.quarkus.redis.datasource.value.ValueCommands;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * One Redis key per slot, owned by the booking that holds it: {@code SET key bookingId NX PX ttl}.
 * Expiry is Redis's job, so a crashed service never leaves a slot blocked for longer than the TTL.
 */
@ApplicationScoped
class RedisCourtHolds implements CourtHolds {

    /** Deletes the key only if this booking still owns it (compare-and-delete). */
    private static final String RELEASE_IF_OWNER = """
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """;

    private final RedisDataSource redis;
    private final ValueCommands<String, String> values;
    private final Duration ttl;
    private final Clock clock;

    RedisCourtHolds(RedisDataSource redis, @ConfigProperty(name = "deuce.booking.hold-ttl") Duration ttl, Clock clock) {
        this.redis = redis;
        this.values = redis.value(String.class);
        this.ttl = ttl;
        this.clock = clock;
    }

    @Override
    public Optional<Instant> tryHold(Slot slot, BookingId booking) {
        // Computed before the SET, so the domain's expiry is never later than Redis's.
        Instant expiresAt = clock.instant().plus(ttl);
        String previousHolder = values.setGet(key(slot), booking.toString(), new SetArgs().nx().px(ttl));
        return previousHolder == null ? Optional.of(expiresAt) : Optional.empty();
    }

    @Override
    public boolean isHeldBy(Slot slot, BookingId booking) {
        return booking.toString().equals(values.get(key(slot)));
    }

    @Override
    public void release(Slot slot, BookingId booking) {
        redis.execute("EVAL", RELEASE_IF_OWNER, "1", key(slot), booking.toString());
    }

    static String key(Slot slot) {
        return "booking:hold:" + slot.court().value() + ":" + slot.startsAt();
    }
}
