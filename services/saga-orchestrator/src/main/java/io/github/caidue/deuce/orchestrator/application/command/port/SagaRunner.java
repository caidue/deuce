package io.github.caidue.deuce.orchestrator.application.command.port;

import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.SagaOutcome;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import java.util.Optional;

/** Starts a durable saga (Temporal workflow), named by its booking id. */
public interface SagaRunner {

    /** Starts the saga (or joins it) and waits a bounded time. Empty if it is still running; it completes later. */
    Optional<SagaOutcome> run(SagaRequest request);

    /** Starts the saga (or finds it running or finished) and returns at once. */
    void start(SagaRequest request);

    /** Like {@link #run}, for the async orchestrated sagas. */
    Optional<SagaOutcome> runAsync(AsyncSagaRequest request);

    /** Like {@link #start}, for the async orchestrated sagas. */
    void startAsync(AsyncSagaRequest request);
}
