package io.github.caidue.deuce.booking.adapter;

import io.github.caidue.deuce.booking.application.command.port.EpicSagaOrchestrator;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/** Stands in for saga-orchestrator in booking-service tests; the system tests use the real one. */
@Mock
@ApplicationScoped
public class FakeEpicSagaOrchestrator implements EpicSagaOrchestrator {

    static final AtomicReference<Outcome> NEXT = new AtomicReference<>(new Outcome("CONFIRMED", Optional.empty()));

    @Override
    public Outcome run(Request request) {
        return NEXT.get();
    }
}
