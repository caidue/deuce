package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.BookingParticipant;
import jakarta.enterprise.context.ApplicationScoped;

/** Epic saga compensation (Temporal activity): booking-service fails the booking and releases the hold. */
@ApplicationScoped
public class FailBookingUseCase {

    private final BookingParticipant booking;

    FailBookingUseCase(BookingParticipant booking) {
        this.booking = booking;
    }

    public void handle(FailBookingCommand command) {
        booking.fail(command.bookingId(), command.reason());
    }
}
