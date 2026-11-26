package io.github.caidue.deuce.player.adapter;

import io.github.caidue.deuce.player.application.command.port.PaymentChain;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** Stands in for payment-service's chain in player-service tests; the system tests run the real chain. */
@Mock
@ApplicationScoped
public class FakePaymentChain implements PaymentChain {

    static final AtomicReference<String> NEXT_REFUSAL = new AtomicReference<>();

    @Override
    public Outcome continueChain(UUID bookingId, String sagaType, List<Share> shares) {
        String refusal = NEXT_REFUSAL.getAndSet(null);
        return refusal == null ? new Outcome("CONFIRMED", Optional.empty()) : new Outcome("FAILED", Optional.of(refusal));
    }
}
