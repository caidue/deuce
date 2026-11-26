package io.github.caidue.deuce.payment.application.command;

import io.github.caidue.deuce.payment.application.command.port.PaymentIntentRepository;
import io.github.caidue.deuce.payment.domain.PaymentIntent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/**
 * Async orchestrated sagas (ADR 0012): the orchestrator says charge, so the payment intent has its shares and its
 * go-ahead at once. Charges all shares or none and answers with PaymentsCompleted or PaymentsFailed. A booking the
 * orchestrator already refunded (its intent is cancelled) is never charged.
 */
@ApplicationScoped
public class ChargeSharesUseCase {

    private final PaymentIntentRepository intents;
    private final Charging charging;

    ChargeSharesUseCase(PaymentIntentRepository intents, Charging charging) {
        this.intents = intents;
        this.charging = charging;
    }

    @Transactional
    public void handle(ChargeSharesCommand command) {
        PaymentIntent intent = intents.lockOrOpen(command.bookingId());
        intent.sharesRequested(command.sagaType(), command.shares());
        intent.quotaReserved(command.sagaType());
        charging.collectIfReady(intent);
    }
}
