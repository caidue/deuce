package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.Coaches;
import io.github.caidue.deuce.coaching.domain.Coach;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/** Registers a coach or changes the prices; booked lessons keep theirs. */
@ApplicationScoped
public class RegisterCoachUseCase {

    private final Coaches coaches;

    RegisterCoachUseCase(Coaches coaches) {
        this.coaches = coaches;
    }

    @Transactional
    public void handle(RegisterCoachCommand command) {
        coaches.register(new Coach(command.coachId(), command.name(), command.lessonPriceCents(), command.courtFeeCents()));
    }
}
