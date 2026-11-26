package io.github.caidue.deuce.payment.application.command;

import io.github.caidue.deuce.payment.application.command.port.PaymentProvider;
import io.github.caidue.deuce.payment.application.command.port.PayoutRepository;
import io.github.caidue.deuce.payment.domain.Payout;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.util.UUID;

/**
 * Pays out once per key (ADR 0018). The provider remembers the key too, so a retry after a crash between the
 * provider's answer and our commit finds the same payout instead of paying twice.
 */
@ApplicationScoped
public class PayOutUseCase {

    private final PayoutRepository payouts;
    private final PaymentProvider provider;
    private final Clock clock;

    PayOutUseCase(PayoutRepository payouts, PaymentProvider provider, Clock clock) {
        this.payouts = payouts;
        this.provider = provider;
        this.clock = clock;
    }

    @Transactional
    public Payout handle(PayOutCommand command) {
        return payouts.byIdempotencyKey(command.idempotencyKey()).orElseGet(() -> {
            String reference = provider.payOut(command.idempotencyKey(), command.payee(), command.amountCents());
            Payout payout = new Payout(UUID.randomUUID(), command.reference(), command.payee(), command.amountCents(),
                    command.idempotencyKey(), reference, clock.instant());
            payouts.add(payout);
            return payout;
        });
    }
}
