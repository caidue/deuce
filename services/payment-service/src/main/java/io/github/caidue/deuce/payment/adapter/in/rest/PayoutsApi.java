package io.github.caidue.deuce.payment.adapter.in.rest;

import io.github.caidue.deuce.payment.adapter.in.rest.contract.model.Payout;
import io.github.caidue.deuce.payment.adapter.in.rest.contract.model.PayoutRequest;
import io.github.caidue.deuce.payment.adapter.in.rest.contract.resources.PayoutsResource;
import io.github.caidue.deuce.payment.application.command.PayOutCommand;
import io.github.caidue.deuce.payment.application.command.PayOutUseCase;
import io.github.caidue.deuce.payment.application.query.ListPayoutsQuery;
import io.github.caidue.deuce.payment.application.query.ListPayoutsQueryHandler;
import jakarta.ws.rs.BadRequestException;
import java.util.List;
import java.util.UUID;

/** contracts/openapi/payment-service.yaml, used by coaching-service for lesson payouts (ADR 0018). */
public class PayoutsApi implements PayoutsResource {

    private final PayOutUseCase payOut;
    private final ListPayoutsQueryHandler listPayouts;

    PayoutsApi(PayOutUseCase payOut, ListPayoutsQueryHandler listPayouts) {
        this.payOut = payOut;
        this.listPayouts = listPayouts;
    }

    @Override
    public Payout payOut(String idempotencyKey, PayoutRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BadRequestException("Idempotency-Key is required");
        }
        var payout = payOut.handle(new PayOutCommand(request.getReference(), request.getPayee(), request.getAmountCents(),
                idempotencyKey));
        return new Payout().id(payout.id()).reference(payout.reference()).payee(payout.payee())
                .amountCents(payout.amountCents()).status(payout.status().name());
    }

    @Override
    public List<Payout> listPayouts(UUID reference) {
        return listPayouts.handle(new ListPayoutsQuery(reference)).stream()
                .map(view -> new Payout().id(view.id()).reference(view.reference()).payee(view.payee())
                        .amountCents(view.amountCents()).status(view.status()))
                .toList();
    }
}
