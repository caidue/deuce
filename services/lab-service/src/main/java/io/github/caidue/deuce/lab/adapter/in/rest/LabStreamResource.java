package io.github.caidue.deuce.lab.adapter.in.rest;

import io.github.caidue.deuce.lab.application.live.LiveEvent;
import io.github.caidue.deuce.lab.application.query.WatchLabQuery;
import io.github.caidue.deuce.lab.application.query.WatchLabQueryHandler;
import io.smallrye.mutiny.Multi;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.time.Duration;
import java.time.Instant;
import org.jboss.resteasy.reactive.RestStreamElementType;

/**
 * Server-Sent Events for the UI: every saga step and run change as JSON, plus a heartbeat every 15 s so proxies
 * keep the connection open. Events before connecting are not replayed; GET /lab/runs has the history.
 */
@Path("/lab/stream")
public class LabStreamResource {

    private final WatchLabQueryHandler watchLab;

    LabStreamResource(WatchLabQueryHandler watchLab) {
        this.watchLab = watchLab;
    }

    @GET
    @Produces(MediaType.SERVER_SENT_EVENTS)
    @RestStreamElementType(MediaType.APPLICATION_JSON)
    public Multi<LiveEvent> stream() {
        Multi<LiveEvent> heartbeats = Multi.createFrom().ticks().every(Duration.ofSeconds(15))
                .map(tick -> new LiveEvent("heartbeat", null, null, Instant.now()));
        return Multi.createBy().merging().streams(Multi.createFrom().publisher(watchLab.handle(new WatchLabQuery())),
                heartbeats);
    }
}
