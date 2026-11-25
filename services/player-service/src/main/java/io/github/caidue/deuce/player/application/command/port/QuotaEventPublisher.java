package io.github.caidue.deuce.player.application.command.port;

import io.github.caidue.deuce.player.domain.QuotaEvent;
import java.util.List;

/** Publishes quota events in the current transaction (transactional outbox). */
public interface QuotaEventPublisher {

    void publish(List<QuotaEvent> events);
}
