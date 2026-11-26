package io.github.caidue.deuce.payment.application.command;

import io.github.caidue.deuce.payment.application.command.port.PaymentProvider;
import io.github.caidue.deuce.payment.application.command.port.PayoutRepository;
import io.github.caidue.deuce.payment.domain.NotPaidOut;
import io.github.caidue.deuce.payment.domain.Payout;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/**
 * Takes a payout back from its payee (ADR 0021), once: a reversed payout stays reversed, and the provider remembers the
 * key, so a retry after a crash finds the same reversal. While the payee cannot be reached it throws and nothing changes.
 */
@ApplicationScoped
public class ReversePayoutUseCase {

    private final PayoutRepository payouts;
    private final PaymentProvider provider;
    private final Clock clock;

    ReversePayoutUseCase(PayoutRepository payouts, PaymentProvider provider, Clock clock) {
        this.payouts = payouts;
        this.provider = provider;
        this.clock = clock;
    }

    @Transactional
    public Payout handle(ReversePayoutCommand command) {
        Payout payout = payouts.lock(command.reference(), command.payee())
                .orElseThrow(() -> new NotPaidOut(command.reference(), command.payee()));
        if (!payout.isReversed()) {
            String reference = provider.reversePayout(command.idempotencyKey(), payout.payee(), payout.amountCents());
            payout.reversed(reference, clock.instant());
            payouts.save(payout);
        }
        return payout;
    }
}
