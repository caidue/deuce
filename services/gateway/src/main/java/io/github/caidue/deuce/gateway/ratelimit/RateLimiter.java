package io.github.caidue.deuce.gateway.ratelimit;

import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.proxy.AsyncProxyManager;
import io.github.bucket4j.redis.lettuce.Bucket4jLettuce;
import io.github.caidue.deuce.gateway.config.GatewayConfig;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.codec.ByteArrayCodec;
import io.lettuce.core.codec.RedisCodec;
import io.lettuce.core.codec.StringCodec;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Duration;
import java.util.concurrent.CompletionStage;
import org.jboss.logging.Logger;

/**
 * One token bucket per player, kept in Redis so that every gateway instance counts the same attempts (Bucket4j,
 * compare-and-swap on the bucket's state). A bucket disappears from Redis once it would be full again.
 *
 * <p>Fails open: if Redis cannot answer, the request passes. The limit protects the club from bursts; it is not what
 * keeps bookings correct (the slot holds and the sagas do that), so losing it for a while is the smaller harm.
 */
@ApplicationScoped
public class RateLimiter {

    private static final Logger LOG = Logger.getLogger(RateLimiter.class);
    private static final String KEY_PREFIX = "ratelimit:booking-attempts:";

    private final RedisClient client;
    private final StatefulRedisConnection<String, byte[]> connection;
    private final AsyncProxyManager<String> buckets;
    private final BucketConfiguration bucket;

    RateLimiter(GatewayConfig config) {
        GatewayConfig.RateLimit limit = config.rateLimit();
        client = RedisClient.create(limit.redisUrl());
        connection = client.connect(RedisCodec.of(StringCodec.UTF8, ByteArrayCodec.INSTANCE));
        buckets = Bucket4jLettuce.casBasedBuilder(connection)
                .expirationAfterWrite(ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(Duration.ofSeconds(10)))
                .build()
                .asAsync();
        bucket = BucketConfiguration.builder()
                .addLimit(b -> b.capacity(limit.capacity()).refillGreedy(limit.refillTokens(), limit.refillPeriod()))
                .build();
    }

    /** Takes one attempt from the player's bucket. */
    public CompletionStage<Decision> tryAcquire(String player) {
        return buckets.builder().build(KEY_PREFIX + player, bucket).tryConsumeAndReturnRemaining(1)
                .thenApply(RateLimiter::decision)
                .exceptionally(error -> {
                    LOG.warnf("Rate limit for %s unknown, letting the request pass: %s", player, error.getMessage());
                    return new Decision(true, -1, Duration.ZERO);
                });
    }

    private static Decision decision(ConsumptionProbe probe) {
        return new Decision(probe.isConsumed(), probe.getRemainingTokens(),
                Duration.ofNanos(probe.getNanosToWaitForRefill()));
    }

    /** Whether the attempt may pass, how many are left, and how long to wait for the next one when it may not. */
    public record Decision(boolean allowed, long remaining, Duration retryAfter) {}

    @PreDestroy
    void close() {
        connection.close();
        client.shutdown();
    }
}
