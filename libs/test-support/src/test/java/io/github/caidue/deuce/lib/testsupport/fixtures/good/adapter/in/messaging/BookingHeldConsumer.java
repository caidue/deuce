package io.github.caidue.deuce.lib.testsupport.fixtures.good.adapter.in.messaging;

import io.github.caidue.deuce.lib.testsupport.fixtures.good.adapter.in.messaging.contract.BookingHeld;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.command.HoldCourtCommand;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.command.HoldCourtUseCase;
import org.eclipse.microprofile.reactive.messaging.Incoming;

public class BookingHeldConsumer {
    private final HoldCourtUseCase holdCourt;

    public BookingHeldConsumer(HoldCourtUseCase holdCourt) {
        this.holdCourt = holdCourt;
    }

    @Incoming("booking-events")
    public void on(BookingHeld event) {
        holdCourt.handle(new HoldCourtCommand(event.getBookingId()));
    }
}
