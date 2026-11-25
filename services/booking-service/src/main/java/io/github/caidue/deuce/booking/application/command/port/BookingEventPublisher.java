package io.github.caidue.deuce.booking.application.command.port;

import io.github.caidue.deuce.booking.domain.BookingEvent;
import java.util.List;

/** Publishes booking events in the current transaction (transactional outbox). */
public interface BookingEventPublisher {

    void publish(List<BookingEvent> events);
}
