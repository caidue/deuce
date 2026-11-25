package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.PaymentParticipant;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import jakarta.enterprise.context.ApplicationScoped;

/** Epic saga step 3 (Temporal activity): payment-service charges one share. The idempotency key makes retries safe. */
@ApplicationScoped
public class ChargeShareUseCase {

    private final PaymentParticipant payments;

    ChargeShareUseCase(PaymentParticipant payments) {
        this.payments = payments;
    }

    public StepResult handle(ChargeShareCommand command) {
        return payments.charge(command.bookingId(), command.share(), command.bookingId() + ":" + command.share().playerId());
    }
}
