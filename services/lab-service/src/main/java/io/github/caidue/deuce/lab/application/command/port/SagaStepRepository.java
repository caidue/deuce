package io.github.caidue.deuce.lab.application.command.port;

import io.github.caidue.deuce.lab.domain.SagaStep;
import java.util.List;
import java.util.UUID;

public interface SagaStepRepository {

    /** Stores the step unless a step with its id is stored already; returns whether it was new. */
    boolean addIfNew(SagaStep step);

    /** The saga's steps in the order they happened. */
    List<SagaStep> forSaga(UUID sagaId);
}
