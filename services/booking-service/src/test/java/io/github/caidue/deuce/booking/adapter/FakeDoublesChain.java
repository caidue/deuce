package io.github.caidue.deuce.booking.adapter;

import io.github.caidue.deuce.booking.application.command.port.DoublesChain;
import io.github.caidue.deuce.booking.domain.Booking;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/** Stands in for player-service's chain in booking-service tests; the system tests run the real chain. */
@Mock
@ApplicationScoped
public class FakeDoublesChain implements DoublesChain {

    static final AtomicReference<Outcome> NEXT =
            new AtomicReference<>(new Outcome("FAILED", Optional.of("QUOTA_REJECTED")));

    @Override
    public Outcome start(Booking heldBooking) {
        return NEXT.get();
    }
}
