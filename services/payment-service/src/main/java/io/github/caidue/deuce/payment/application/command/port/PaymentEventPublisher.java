package io.github.caidue.deuce.payment.application.command.port;

import io.github.caidue.deuce.payment.domain.PaymentEvent;
import java.util.List;

/** Publishes payment events in the current transaction (transactional outbox). */
public interface PaymentEventPublisher {

    void publish(List<PaymentEvent> events);
}
