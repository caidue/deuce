package io.github.caidue.deuce.booking.adapter;

import io.github.caidue.deuce.booking.application.command.port.SagaOrchestrator;
import io.github.caidue.deuce.booking.domain.Booking;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** Stands in for saga-orchestrator in booking-service tests; the system tests use the real one. */
@Mock
@ApplicationScoped
public class FakeSagaOrchestrator implements SagaOrchestrator {

    static final AtomicReference<Outcome> NEXT = new AtomicReference<>(new Outcome("CONFIRMED", Optional.empty()));

    /** Fairy Tale sagas started, by booking id. */
    static final java.util.Set<UUID> STARTED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Override
    public Outcome run(Request request) {
        return NEXT.get();
    }

    @Override
    public void start(Request request) {
        STARTED.add(request.bookingId().value());
    }

    @Override
    public Outcome runAsync(Booking heldBooking) {
        return NEXT.get();
    }

    @Override
    public void startAsync(Booking heldBooking) {
        STARTED.add(heldBooking.id().value());
    }
}
