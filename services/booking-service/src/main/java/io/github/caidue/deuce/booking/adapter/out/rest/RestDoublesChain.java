package io.github.caidue.deuce.booking.adapter.out.rest;

import io.github.caidue.deuce.booking.adapter.out.rest.player.contract.api.DoublesBookingChainApi;
import io.github.caidue.deuce.booking.adapter.out.rest.player.contract.model.ChainShare;
import io.github.caidue.deuce.booking.adapter.out.rest.player.contract.model.QuotaChainRequest;
import io.github.caidue.deuce.booking.application.command.port.DoublesChain;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.PlayerId;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.ZoneOffset;
import java.util.Optional;
import org.eclipse.microprofile.rest.client.inject.RestClient;

/** player-service's chain endpoint, with the client generated from contracts/openapi/player-service.yaml. */
@ApplicationScoped
class RestDoublesChain implements DoublesChain {

    private final DoublesBookingChainApi chain;

    RestDoublesChain(@RestClient DoublesBookingChainApi chain) {
        this.chain = chain;
    }

    @Override
    public Outcome start(Booking booking) {
        var outcome = chain.continueChain(new QuotaChainRequest()
                .bookingId(booking.id().value())
                .sagaType(booking.sagaType())
                .playerIds(booking.players().stream().map(PlayerId::value).toList())
                .slotEndsAt(booking.slot().endsAt().atOffset(ZoneOffset.UTC))
                .shares(booking.shares().stream()
                        .map(share -> new ChainShare().playerId(share.player().value()).amountCents(share.amountCents()))
                        .toList()));
        return new Outcome(outcome.getStatus(), Optional.ofNullable(outcome.getFailureReason()));
    }
}
