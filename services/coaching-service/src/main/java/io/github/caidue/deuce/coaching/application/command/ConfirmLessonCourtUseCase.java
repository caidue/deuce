package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.CourtDesk;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import jakarta.enterprise.context.ApplicationScoped;

/** Saga step 2: confirm the court, before any money moves; it can still fail if the hold ran out. */
@ApplicationScoped
public class ConfirmLessonCourtUseCase {

    private final CourtDesk courts;

    ConfirmLessonCourtUseCase(CourtDesk courts) {
        this.courts = courts;
    }

    public StepResult handle(ConfirmLessonCourtCommand command) {
        return courts.confirm(command.bookingId());
    }
}
