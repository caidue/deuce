package io.github.caidue.deuce.payment.application.command;

import io.github.caidue.deuce.payment.application.command.port.BookingChain;
import io.github.caidue.deuce.payment.domain.Charge;
import io.github.caidue.deuce.payment.domain.Share;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

/**
 * Phone Tag and Time Travel, payment-service's link in the sync choreography (ADR 0012): charge every share, then ask
 * booking-service to confirm and wait. A declined share or a failed confirmation refunds everything charged so far.
 * Every charge commits before the call on, so no transaction spans the chain.
 */
@ApplicationScoped
public class ContinueChainUseCase {

    private static final Logger LOG = Logger.getLogger(ContinueChainUseCase.class);

    private final Charging charging;
    private final BookingChain bookings;

    ContinueChainUseCase(Charging charging, BookingChain bookings) {
        this.charging = charging;
        this.bookings = bookings;
    }

    public ChainOutcome handle(ContinueChainCommand command) {
        for (Share share : command.shares()) {
            Charge charge = charging.chargeOnce(command.bookingId(), share.playerId(), share.amountCents(),
                    command.bookingId() + ":" + share.playerId());
            if (!charge.isCaptured()) {
                charging.refundAll(command.bookingId(), "PAYMENT_DECLINED");
                return ChainOutcome.failed(command.bookingId(), "PAYMENT_DECLINED");
            }
        }
        ChainOutcome confirmation;
        try {
            confirmation = bookings.confirm(command.bookingId())
                    .map(reason -> ChainOutcome.failed(command.bookingId(), reason))
                    .orElse(ChainOutcome.confirmed(command.bookingId()));
        } catch (RuntimeException e) {
            LOG.warnf("booking-service did not confirm booking %s: %s", command.bookingId(), e.getMessage());
            confirmation = ChainOutcome.failed(command.bookingId(), "BOOKING_UNAVAILABLE");
        }
        if (!confirmation.isConfirmed()) {
            charging.refundAll(command.bookingId(), confirmation.failureReason().orElse("NOT_CONFIRMED"));
        }
        return confirmation;
    }
}
