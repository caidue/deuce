package io.github.caidue.deuce.coaching.adapter.out.rest;

import io.github.caidue.deuce.coaching.adapter.out.rest.payment.contract.api.ChargesApi;
import io.github.caidue.deuce.coaching.adapter.out.rest.payment.contract.api.PayoutsApi;
import io.github.caidue.deuce.coaching.adapter.out.rest.payment.contract.model.ChargeRequest;
import io.github.caidue.deuce.coaching.adapter.out.rest.payment.contract.model.PayoutRequest;
import io.github.caidue.deuce.coaching.application.command.port.PaymentDesk;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import java.util.UUID;
import org.eclipse.microprofile.rest.client.inject.RestClient;

/** payment-service (contracts/openapi/payment-service.yaml): the player's charge and the payouts, idempotent per key. */
@ApplicationScoped
class RestPaymentDesk implements PaymentDesk {

    private final ChargesApi charges;
    private final PayoutsApi payouts;

    RestPaymentDesk(@RestClient ChargesApi charges, @RestClient PayoutsApi payouts) {
        this.charges = charges;
        this.payouts = payouts;
    }

    @Override
    public StepResult charge(String idempotencyKey, UUID bookingId, String playerId, long amountCents) {
        try {
            charges.charge(idempotencyKey, new ChargeRequest().bookingId(bookingId).playerId(playerId).amountCents(amountCents));
            return StepResult.ok();
        } catch (WebApplicationException e) {
            if (Problems.isAnswer(e)) {
                return StepResult.no(Problems.type(e));
            }
            throw e;
        }
    }

    @Override
    public void payOut(String idempotencyKey, UUID lessonId, String payee, long amountCents) {
        // 503 PAYEE_UNREACHABLE is thrown on, and Temporal tries again with the same key.
        payouts.payOut(idempotencyKey, new PayoutRequest().reference(lessonId).payee(payee).amountCents(amountCents));
    }
}
