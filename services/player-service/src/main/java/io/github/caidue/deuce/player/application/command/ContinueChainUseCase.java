package io.github.caidue.deuce.player.application.command;

import io.github.caidue.deuce.player.application.command.port.PaymentChain;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

/**
 * Phone Tag and Time Travel, player-service's link in the sync choreography (ADR 0012): reserve quota, hand the
 * booking on to payment-service and wait; release the quota again if anything after it refuses. No transaction
 * spans the call: the reservation commits first, so no player row stays locked while the chain runs.
 */
@ApplicationScoped
public class ContinueChainUseCase {

    private static final Logger LOG = Logger.getLogger(ContinueChainUseCase.class);

    private final QuotaReserving reserving;
    private final QuotaReleasing releasing;
    private final PaymentChain payments;

    ContinueChainUseCase(QuotaReserving reserving, QuotaReleasing releasing, PaymentChain payments) {
        this.reserving = reserving;
        this.releasing = releasing;
        this.payments = payments;
    }

    public ChainOutcome handle(ContinueChainCommand command) {
        QuotaOutcome quota = reserving.reserve(new ReserveQuotaCommand(command.bookingId(), command.playerIds(),
                command.slotEndsAt(), command.sagaType()));
        if (!quota.reserved()) {
            return ChainOutcome.failed(command.bookingId(), "QUOTA_REJECTED");
        }
        ChainOutcome rest;
        try {
            PaymentChain.Outcome outcome = payments.continueChain(command.bookingId(), command.sagaType(),
                    command.shares().stream().map(s -> new PaymentChain.Share(s.playerId(), s.amountCents())).toList());
            rest = new ChainOutcome(command.bookingId(), outcome.status(), outcome.failureReason());
        } catch (RuntimeException e) {
            // The chain's weak spot: payment-service may have charged and confirmed before the answer got lost.
            LOG.warnf("payment-service did not answer for booking %s: %s", command.bookingId(), e.getMessage());
            rest = ChainOutcome.failed(command.bookingId(), "PAYMENT_UNAVAILABLE");
        }
        if (!rest.confirmed()) {
            releasing.release(command.bookingId());
        }
        return rest;
    }
}
