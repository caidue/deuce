package io.github.caidue.deuce.coaching.application.command.port;

import io.github.caidue.deuce.coaching.domain.Coach;
import java.util.Optional;

public interface Coaches {

    /** Loads the coach and locks them until the transaction ends, so two requests for one hour are decided in turn. */
    Optional<Coach> lock(String coachId);

    void register(Coach coach);

    Optional<Coach> find(String coachId);
}
