package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.BookingParticipant;
import io.github.caidue.deuce.orchestrator.application.saga.Hold;
import jakarta.enterprise.context.ApplicationScoped;

/** Epic saga step 1 (Temporal activity): booking-service holds the slot. */
@ApplicationScoped
public class HoldSlotUseCase {

    static final String SAGA_TYPE = "epic";

    private final BookingParticipant booking;

    HoldSlotUseCase(BookingParticipant booking) {
        this.booking = booking;
    }

    public Hold handle(HoldSlotCommand command) {
        return booking.hold(command.request(), SAGA_TYPE);
    }
}
