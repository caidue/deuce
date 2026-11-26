package io.github.caidue.deuce.gateway.routing;

import io.github.caidue.deuce.gateway.config.GatewayConfig;
import io.github.caidue.deuce.gateway.ratelimit.RateLimiter;
import io.vertx.core.Context;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpClient;
import io.vertx.core.http.HttpClientOptions;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import io.vertx.httpproxy.HttpProxy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import java.util.List;
import org.jboss.logging.Logger;

/**
 * Forwards every configured path prefix to its service (Vert.x HTTP Proxy). Booking attempts (POST on the limited
 * paths) first take a token from the player's bucket; without one the gateway answers 429 with Retry-After and the
 * service never sees the request.
 *
 * <p>The player is named by the {@code X-Player-Id} header (there is no login yet); requests without it are counted
 * per client address.
 */
@ApplicationScoped
public class GatewayRoutes {

    static final String PLAYER_HEADER = "X-Player-Id";
    private static final Logger LOG = Logger.getLogger(GatewayRoutes.class);
    /** Before Quarkus' own routes, so a forwarded path never reaches a local resource. */
    private static final int ORDER = -100;

    private final GatewayConfig config;
    private final RateLimiter limiter;

    GatewayRoutes(GatewayConfig config, RateLimiter limiter) {
        this.config = config;
        this.limiter = limiter;
    }

    void register(@Observes Router router, Vertx vertx) {
        HttpClient client = vertx.createHttpClient(new HttpClientOptions().setMaxPoolSize(200));
        List<String> limited = config.rateLimit().paths();
        config.backends().forEach((name, backend) -> {
            HttpProxy proxy = HttpProxy.reverseProxy(client).origin(backend.url().getPort(), backend.url().getHost());
            for (String path : backend.paths()) {
                boolean limits = limited.contains(path);
                router.route(path).order(ORDER).handler(ctx -> forward(ctx, proxy, limits));
                router.route(path + "/*").order(ORDER).handler(ctx -> forward(ctx, proxy, false));
                LOG.infof("%s -> %s %s%s", path, name, backend.url(), limits ? " (booking attempts rate limited)" : "");
            }
        });
    }

    private void forward(RoutingContext ctx, HttpProxy proxy, boolean limits) {
        HttpServerRequest request = ctx.request();
        if (!limits || request.method() != HttpMethod.POST) {
            proxy.handle(request);
            return;
        }
        request.pause();   // the body must wait for the decision, which comes from Redis
        Context context = Vertx.currentContext();
        limiter.tryAcquire(player(request)).whenComplete((decision, error) -> context.runOnContext(v -> {
            if (error == null && !decision.allowed()) {
                tooManyAttempts(ctx, decision);
            } else {
                proxy.handle(request);
            }
        }));
    }

    private static void tooManyAttempts(RoutingContext ctx, RateLimiter.Decision decision) {
        long seconds = Math.max(1, (long) Math.ceil(decision.retryAfter().toMillis() / 1000.0));
        ctx.request().resume();
        ctx.response().setStatusCode(429)
                .putHeader("Retry-After", Long.toString(seconds))
                .putHeader("Content-Type", "application/problem+json")
                .end(new JsonObject().put("type", "RATE_LIMITED").put("status", 429)
                        .put("detail", "Too many booking attempts; try again in %d s".formatted(seconds)).encode());
    }

    private static String player(HttpServerRequest request) {
        String player = request.getHeader(PLAYER_HEADER);
        return player != null && !player.isBlank() ? player : "address:" + request.remoteAddress().hostAddress();
    }
}
