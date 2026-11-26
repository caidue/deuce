package io.github.caidue.deuce.lab.application.command.port;

import io.github.caidue.deuce.lab.domain.Run;
import java.util.Optional;

public interface RunRepository {

    void save(Run run);

    /** The oldest run that is still QUEUED. */
    Optional<Run> nextQueued();
}
