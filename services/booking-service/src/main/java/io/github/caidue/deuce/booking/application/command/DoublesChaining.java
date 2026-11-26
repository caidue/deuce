package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.DoublesChain;
import io.github.caidue.deuce.booking.domain.Booking;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;
import org.jboss.logging.Logger;

/**
 * Runs the sync choreography for a held booking (not a use case itself, ADR 0012): starts the chain and waits.
 * payment-service confirms the booking at the end of the chain; when the chain says FAILED, the booking fails here.
 * Holds no transaction while it waits, because the chain calls back into booking-service.
 */
@ApplicationScoped
public class DoublesChaining {

    private static final Logger LOG = Logger.getLogger(DoublesChaining.class);

    private final DoublesChain chain;
    private final DoublesFailing failing;

    DoublesChaining(DoublesChain chain, DoublesFailing failing) {
        this.chain = chain;
        this.failing = failing;
    }

    public void run(Booking heldBooking) {
        DoublesChain.Outcome outcome;
        try {
            outcome = chain.start(heldBooking);
        } catch (RuntimeException e) {
            LOG.warnf("player-service did not answer for booking %s: %s", heldBooking.id(), e.getMessage());
            outcome = new DoublesChain.Outcome("FAILED", Optional.of("PLAYER_UNAVAILABLE"));
        }
        if (!outcome.confirmed()) {
            failing.fail(heldBooking.id(), outcome.failureReason().orElse("NOT_CONFIRMED"));
        }
    }
}
