package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.PaymentParticipant;
import jakarta.enterprise.context.ApplicationScoped;

/** Epic saga compensation (Temporal activity): payment-service refunds every captured share. */
@ApplicationScoped
public class RefundChargesUseCase {

    private final PaymentParticipant payments;

    RefundChargesUseCase(PaymentParticipant payments) {
        this.payments = payments;
    }

    public void handle(RefundChargesCommand command) {
        payments.refundAll(command.bookingId());
    }
}
