package io.github.caidue.deuce.player.adapter.out.rest;

import io.github.caidue.deuce.player.adapter.out.rest.payment.contract.api.DoublesBookingChainApi;
import io.github.caidue.deuce.player.adapter.out.rest.payment.contract.model.ChainShare;
import io.github.caidue.deuce.player.adapter.out.rest.payment.contract.model.PaymentChainRequest;
import io.github.caidue.deuce.player.application.command.port.PaymentChain;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.eclipse.microprofile.rest.client.inject.RestClient;

/** payment-service's chain endpoint, with the client generated from contracts/openapi/payment-service.yaml. */
@ApplicationScoped
class RestPaymentChain implements PaymentChain {

    private final DoublesBookingChainApi chain;

    RestPaymentChain(@RestClient DoublesBookingChainApi chain) {
        this.chain = chain;
    }

    @Override
    public Outcome continueChain(UUID bookingId, String sagaType, List<Share> shares) {
        var outcome = chain.continueChain(new PaymentChainRequest().bookingId(bookingId).sagaType(sagaType)
                .shares(shares.stream().map(s -> new ChainShare().playerId(s.playerId()).amountCents(s.amountCents()))
                        .toList()));
        return new Outcome(outcome.getStatus(), Optional.ofNullable(outcome.getFailureReason()));
    }
}
