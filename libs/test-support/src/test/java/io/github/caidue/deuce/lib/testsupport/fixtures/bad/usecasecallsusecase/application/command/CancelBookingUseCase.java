package io.github.caidue.deuce.lib.testsupport.fixtures.bad.usecasecallsusecase.application.command;

public class CancelBookingUseCase {
    private final ReleaseCourtUseCase releaseCourt = new ReleaseCourtUseCase();

    public void handle(CancelBookingCommand command) {
        releaseCourt.handle(new ReleaseCourtCommand(command.bookingId()));
    }
}
