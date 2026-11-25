package io.github.caidue.deuce.orchestrator.adapter.out.rest;

import io.github.caidue.deuce.orchestrator.adapter.out.rest.payment.contract.api.ChargesApi;
import io.github.caidue.deuce.orchestrator.adapter.out.rest.payment.contract.api.RefundsApi;
import io.github.caidue.deuce.orchestrator.adapter.out.rest.payment.contract.model.ChargeRequest;
import io.github.caidue.deuce.orchestrator.adapter.out.rest.payment.contract.model.RefundRequest;
import io.github.caidue.deuce.orchestrator.application.command.port.PaymentParticipant;
import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import java.util.Set;
import java.util.UUID;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@ApplicationScoped
class RestPaymentParticipant implements PaymentParticipant {

    private final ChargesApi charges;
    private final RefundsApi refunds;

    RestPaymentParticipant(@RestClient ChargesApi charges, @RestClient RefundsApi refunds) {
        this.charges = charges;
        this.refunds = refunds;
    }

    @Override
    public StepResult charge(UUID bookingId, ShareDue share, String idempotencyKey) {
        try {
            charges.charge(idempotencyKey, new ChargeRequest().bookingId(bookingId).playerId(share.playerId())
                    .amountCents(share.amountCents()));
            return StepResult.ok();
        } catch (WebApplicationException e) {
            if (Problems.isBusinessAnswer(e, Set.of(402))) {
                return StepResult.rejected(Problems.type(e));
            }
            throw e;
        }
    }

    @Override
    public void refundAll(UUID bookingId) {
        refunds.refund(new RefundRequest().bookingId(bookingId));
    }
}
