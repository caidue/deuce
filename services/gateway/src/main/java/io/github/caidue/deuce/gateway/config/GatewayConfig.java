package io.github.caidue.deuce.gateway.config;

import io.smallrye.config.ConfigMapping;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/** Where the services run, which paths each one serves, and how often a player may try to book (ADR 0014). */
@ConfigMapping(prefix = "deuce.gateway")
public interface GatewayConfig {

    /** Service name → where it runs and which path prefixes the gateway forwards to it. */
    Map<String, Backend> backends();

    RateLimit rateLimit();

    interface Backend {

        URI url();

        /** Path prefixes, e.g. /bookings: forwards /bookings and everything below it. */
        List<String> paths();
    }

    /**
     * A token bucket per player: {@code capacity} attempts at once, then {@code refillTokens} more per
     * {@code refillPeriod}. Only the listed paths are limited, and only for POST (booking attempts).
     */
    interface RateLimit {

        String redisUrl();

        long capacity();

        long refillTokens();

        Duration refillPeriod();

        List<String> paths();
    }
}
