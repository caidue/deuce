package io.github.caidue.deuce.lib.testsupport.fixtures.good.adapter.in.rest;

import io.github.caidue.deuce.lib.testsupport.fixtures.good.adapter.in.rest.contract.BookingsApi;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.command.CancelBookingCommand;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.command.CancelBookingUseCase;

public class BookingsApiResource implements BookingsApi {
    private final CancelBookingUseCase cancelBooking;

    public BookingsApiResource(CancelBookingUseCase cancelBooking) {
        this.cancelBooking = cancelBooking;
    }

    @Override
    public void cancel(String id) {
        cancelBooking.handle(new CancelBookingCommand(id));
    }
}
