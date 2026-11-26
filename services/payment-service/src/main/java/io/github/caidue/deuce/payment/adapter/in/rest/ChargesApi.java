package io.github.caidue.deuce.payment.adapter.in.rest;

import io.github.caidue.deuce.payment.adapter.in.rest.contract.model.Charge;
import io.github.caidue.deuce.payment.adapter.in.rest.contract.model.ChargeRequest;
import io.github.caidue.deuce.payment.adapter.in.rest.contract.resources.ChargesResource;
import io.github.caidue.deuce.payment.application.command.ChargePlayerCommand;
import io.github.caidue.deuce.payment.application.command.ChargePlayerUseCase;
import io.github.caidue.deuce.payment.application.query.ListChargesQuery;
import io.github.caidue.deuce.payment.application.query.ListChargesQueryHandler;
import jakarta.ws.rs.BadRequestException;
import java.util.List;
import java.util.UUID;

/** contracts/openapi/payment-service.yaml, used by saga-orchestrator (Epic) and the lab. */
public class ChargesApi implements ChargesResource {

    private final ChargePlayerUseCase chargePlayer;
    private final ListChargesQueryHandler listCharges;

    ChargesApi(ChargePlayerUseCase chargePlayer, ListChargesQueryHandler listCharges) {
        this.chargePlayer = chargePlayer;
        this.listCharges = listCharges;
    }

    @Override
    public Charge charge(String idempotencyKey, ChargeRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BadRequestException("Idempotency-Key is required");
        }
        io.github.caidue.deuce.payment.domain.Charge charge = chargePlayer.handle(new ChargePlayerCommand(
                request.getBookingId(), request.getPlayerId(), request.getAmountCents(), idempotencyKey));
        if (!charge.isCaptured() && charge.status() == io.github.caidue.deuce.payment.domain.Charge.Status.DECLINED) {
            throw new PaymentDeclinedException(charge.playerId());
        }
        return new Charge().id(charge.id()).bookingId(charge.bookingId()).playerId(charge.playerId())
                .amountCents(charge.amountCents()).status(charge.status().name());
    }

    @Override
    public List<Charge> listCharges(UUID bookingId) {
        return listCharges.handle(new ListChargesQuery(bookingId)).stream()
                .map(view -> new Charge().id(view.id()).bookingId(view.bookingId()).playerId(view.playerId())
                        .amountCents(view.amountCents()).status(view.status()).refundedCents(view.refundedCents()))
                .toList();
    }
}
