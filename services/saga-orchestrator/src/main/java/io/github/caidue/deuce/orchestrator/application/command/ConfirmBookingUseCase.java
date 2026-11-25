package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.BookingParticipant;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import jakarta.enterprise.context.ApplicationScoped;

/** Epic saga step 4 (Temporal activity): booking-service confirms, or fails if the hold expired. */
@ApplicationScoped
public class ConfirmBookingUseCase {

    private final BookingParticipant booking;

    ConfirmBookingUseCase(BookingParticipant booking) {
        this.booking = booking;
    }

    public StepResult handle(ConfirmBookingCommand command) {
        return booking.confirm(command.bookingId());
    }
}
