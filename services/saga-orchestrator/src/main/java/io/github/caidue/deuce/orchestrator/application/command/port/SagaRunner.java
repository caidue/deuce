package io.github.caidue.deuce.orchestrator.application.command.port;

import io.github.caidue.deuce.orchestrator.application.saga.SagaOutcome;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import java.util.Optional;

/** Starts a durable saga (Temporal workflow) and waits a bounded time for its outcome. */
public interface SagaRunner {

    /** Empty if the saga is still running when the wait ends; it completes in the background. */
    Optional<SagaOutcome> runEpic(SagaRequest request);
}
