package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.SagaRunner;
import jakarta.enterprise.context.ApplicationScoped;

/** REST: start a held booking as a Parallel saga without waiting (ADR 0012). */
@ApplicationScoped
public class StartParallelSagaUseCase {

    private final SagaRunner runner;

    StartParallelSagaUseCase(SagaRunner runner) {
        this.runner = runner;
    }

    public void handle(StartParallelSagaCommand command) {
        runner.startAsync(command.request());
    }
}
