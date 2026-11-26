package io.github.caidue.deuce.payment.adapter.in.rest;

import io.github.caidue.deuce.payment.adapter.in.rest.contract.model.ChainOutcome;
import io.github.caidue.deuce.payment.adapter.in.rest.contract.model.PaymentChainRequest;
import io.github.caidue.deuce.payment.adapter.in.rest.contract.resources.DoublesBookingChainResource;
import io.github.caidue.deuce.payment.application.command.ContinueChainCommand;
import io.github.caidue.deuce.payment.application.command.ContinueChainUseCase;
import io.github.caidue.deuce.payment.domain.Share;

/** contracts/openapi/payment-service.yaml: payment-service's link in the sync choreography, called by player-service. */
public class DoublesBookingChainApi implements DoublesBookingChainResource {

    private final ContinueChainUseCase continueChain;

    DoublesBookingChainApi(ContinueChainUseCase continueChain) {
        this.continueChain = continueChain;
    }

    @Override
    public ChainOutcome continueChain(PaymentChainRequest request) {
        var outcome = continueChain.handle(new ContinueChainCommand(request.getBookingId(), request.getSagaType(),
                request.getShares().stream().map(s -> new Share(s.getPlayerId(), s.getAmountCents())).toList()));
        return new ChainOutcome().bookingId(outcome.bookingId()).status(outcome.status())
                .failureReason(outcome.failureReason().orElse(null));
    }
}
