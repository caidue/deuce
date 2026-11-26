package io.github.caidue.deuce.lab.application.query;

import io.github.caidue.deuce.lab.application.live.LiveEvent;
import io.github.caidue.deuce.lab.application.query.port.LiveFeed;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.concurrent.Flow;

@ApplicationScoped
public class WatchLabQueryHandler {

    private final LiveFeed feed;

    WatchLabQueryHandler(LiveFeed feed) {
        this.feed = feed;
    }

    public Flow.Publisher<LiveEvent> handle(WatchLabQuery query) {
        return feed.events();
    }
}
