package io.github.caidue.deuce.payment.application.command;

import io.github.caidue.deuce.payment.application.command.port.PaymentIntentRepository;
import io.github.caidue.deuce.payment.domain.PaymentIntent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/** Anthology saga, step 3: quota is reserved, so charge the shares (once they are known). */
@ApplicationScoped
public class RecordQuotaReservedUseCase {

    private final PaymentIntentRepository intents;
    private final Charging charging;

    RecordQuotaReservedUseCase(PaymentIntentRepository intents, Charging charging) {
        this.intents = intents;
        this.charging = charging;
    }

    @Transactional
    public void handle(RecordQuotaReservedCommand command) {
        PaymentIntent intent = intents.lockOrOpen(command.bookingId());
        intent.quotaReserved(command.sagaType());
        charging.collectIfReady(intent);
    }
}
