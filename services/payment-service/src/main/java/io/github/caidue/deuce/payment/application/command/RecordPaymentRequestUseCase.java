package io.github.caidue.deuce.payment.application.command;

import io.github.caidue.deuce.payment.application.command.port.PaymentIntentRepository;
import io.github.caidue.deuce.payment.domain.PaymentIntent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/** Anthology saga: remember what each player owes; charge if the quota is reserved already. */
@ApplicationScoped
public class RecordPaymentRequestUseCase {

    private final PaymentIntentRepository intents;
    private final Charging charging;

    RecordPaymentRequestUseCase(PaymentIntentRepository intents, Charging charging) {
        this.intents = intents;
        this.charging = charging;
    }

    @Transactional
    public void handle(RecordPaymentRequestCommand command) {
        PaymentIntent intent = intents.lockOrOpen(command.bookingId());
        intent.sharesRequested(command.sagaType(), command.shares());
        charging.collectIfReady(intent);
    }
}
