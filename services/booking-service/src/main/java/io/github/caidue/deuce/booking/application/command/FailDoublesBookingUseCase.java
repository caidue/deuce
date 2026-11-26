package io.github.caidue.deuce.booking.application.command;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/**
 * Compensation for saga step 1: the booking fails and its hold is released. Failing it again changes nothing.
 * Used by the orchestrator (REST) and by the Anthology saga (QuotaRejected, PaymentsFailed).
 */
@ApplicationScoped
public class FailDoublesBookingUseCase {

    private final DoublesFailing failing;

    FailDoublesBookingUseCase(DoublesFailing failing) {
        this.failing = failing;
    }

    @Transactional
    public DoublesBookingResult handle(FailDoublesBookingCommand command) {
        return DoublesBookingResult.of(failing.fail(command.booking(), command.reason()));
    }
}
