package io.github.caidue.deuce.gateway;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServer;
import io.vertx.core.json.JsonObject;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.testcontainers.containers.GenericContainer;

/**
 * Stands in for the services and Redis: a real Redis (the rate limiter's buckets) and one HTTP server that answers
 * every request with what it received, so a test sees what the gateway forwarded.
 */
public class EchoBackendAndRedis implements QuarkusTestResourceLifecycleManager {

    private final GenericContainer<?> redis = new GenericContainer<>("redis:8.8.4").withExposedPorts(6379);
    private Vertx vertx;

    @Override
    public Map<String, String> start() {
        redis.start();
        vertx = Vertx.vertx();
        HttpServer server = vertx.createHttpServer().requestHandler(request -> request.body().onSuccess(body ->
                request.response().setStatusCode("POST".equals(request.method().name()) ? 202 : 200)
                        .putHeader("Content-Type", "application/json")
                        .end(new JsonObject().put("method", request.method().name()).put("path", request.uri())
                                .put("player", request.getHeader("X-Player-Id")).put("body", body.toString()).encode())));
        try {
            server.listen(0).toCompletionStage().toCompletableFuture().get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("echo backend did not start", e);
        }
        String echo = "http://localhost:" + server.actualPort();
        return Map.of(
                "deuce.gateway.backends.booking.url", echo,
                "deuce.gateway.backends.player.url", echo,
                "deuce.gateway.backends.notification.url", echo,
                "deuce.gateway.backends.weather.url", echo,
                "deuce.gateway.backends.lab.url", echo,
                "deuce.gateway.backends.tournament.url", echo,
                "deuce.gateway.backends.coaching.url", echo,
                "deuce.gateway.rate-limit.redis-url", "redis://%s:%d".formatted(redis.getHost(), redis.getMappedPort(6379)),
                "deuce.gateway.rate-limit.capacity", "3",
                "deuce.gateway.rate-limit.refill-period", "PT1M");
    }

    @Override
    public void stop() {
        if (vertx != null) {
            vertx.close();
        }
        redis.stop();
    }
}
