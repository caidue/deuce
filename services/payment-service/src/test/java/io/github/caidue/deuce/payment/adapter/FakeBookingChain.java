package io.github.caidue.deuce.payment.adapter;

import io.github.caidue.deuce.payment.application.command.port.BookingChain;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** Stands in for booking-service's confirmation in payment-service tests; the system tests run the real chain. */
@Mock
@ApplicationScoped
public class FakeBookingChain implements BookingChain {

    static final AtomicReference<String> NEXT_REFUSAL = new AtomicReference<>();

    @Override
    public Optional<String> confirm(UUID bookingId) {
        return Optional.ofNullable(NEXT_REFUSAL.getAndSet(null));
    }
}
