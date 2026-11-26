package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.CourtDesk;
import jakarta.enterprise.context.ApplicationScoped;

/** Compensation of steps 1 and 2: give the court back. */
@ApplicationScoped
public class CancelLessonCourtUseCase {

    private final CourtDesk courts;

    CancelLessonCourtUseCase(CourtDesk courts) {
        this.courts = courts;
    }

    public void handle(CancelLessonCourtCommand command) {
        courts.cancel(command.bookingId());
    }
}
