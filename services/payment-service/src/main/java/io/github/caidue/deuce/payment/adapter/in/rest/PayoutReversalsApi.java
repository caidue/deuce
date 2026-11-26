package io.github.caidue.deuce.payment.adapter.in.rest;

import io.github.caidue.deuce.payment.adapter.in.rest.contract.model.Payout;
import io.github.caidue.deuce.payment.adapter.in.rest.contract.model.PayoutReversalRequest;
import io.github.caidue.deuce.payment.adapter.in.rest.contract.resources.PayoutReversalsResource;
import io.github.caidue.deuce.payment.application.command.ReversePayoutCommand;
import io.github.caidue.deuce.payment.application.command.ReversePayoutUseCase;
import jakarta.ws.rs.BadRequestException;

/** contracts/openapi/payment-service.yaml, used by coaching-service when a lesson is cancelled (ADR 0021). */
public class PayoutReversalsApi implements PayoutReversalsResource {

    private final ReversePayoutUseCase reversePayout;

    PayoutReversalsApi(ReversePayoutUseCase reversePayout) {
        this.reversePayout = reversePayout;
    }

    @Override
    public Payout reversePayout(String idempotencyKey, PayoutReversalRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BadRequestException("Idempotency-Key is required");
        }
        var payout = reversePayout.handle(new ReversePayoutCommand(request.getReference(), request.getPayee(), idempotencyKey));
        return new Payout().id(payout.id()).reference(payout.reference()).payee(payout.payee())
                .amountCents(payout.amountCents()).status(payout.status().name());
    }
}
