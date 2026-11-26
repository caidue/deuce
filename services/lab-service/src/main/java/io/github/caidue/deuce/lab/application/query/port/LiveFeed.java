package io.github.caidue.deuce.lab.application.query.port;

import io.github.caidue.deuce.lab.application.live.LiveEvent;
import java.util.concurrent.Flow;

/** The lab's live stream: every new saga step and run change, from the moment of subscribing. */
public interface LiveFeed {

    Flow.Publisher<LiveEvent> events();
}
