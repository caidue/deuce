package io.github.caidue.deuce.player.adapter.in.rest;

import io.github.caidue.deuce.player.adapter.in.rest.contract.model.ChainOutcome;
import io.github.caidue.deuce.player.adapter.in.rest.contract.model.QuotaChainRequest;
import io.github.caidue.deuce.player.adapter.in.rest.contract.resources.DoublesBookingChainResource;
import io.github.caidue.deuce.player.application.command.ContinueChainCommand;
import io.github.caidue.deuce.player.application.command.ContinueChainUseCase;
import io.github.caidue.deuce.player.application.command.ChainShare;

/** contracts/openapi/player-service.yaml: player-service's link in the sync choreography, called by booking-service. */
public class DoublesBookingChainApi implements DoublesBookingChainResource {

    private final ContinueChainUseCase continueChain;

    DoublesBookingChainApi(ContinueChainUseCase continueChain) {
        this.continueChain = continueChain;
    }

    @Override
    public ChainOutcome continueChain(QuotaChainRequest request) {
        var outcome = continueChain.handle(new ContinueChainCommand(request.getBookingId(), request.getSagaType(),
                request.getPlayerIds(), request.getSlotEndsAt().toInstant(),
                request.getShares().stream().map(s -> new ChainShare(s.getPlayerId(), s.getAmountCents())).toList()));
        return new ChainOutcome().bookingId(outcome.bookingId()).status(outcome.status())
                .failureReason(outcome.failureReason().orElse(null));
    }
}
