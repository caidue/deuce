package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.SagaRunner;
import io.github.caidue.deuce.orchestrator.application.saga.SagaOutcome;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

/** REST: run a doubles booking as an Epic saga and wait a bounded time for the outcome. */
@ApplicationScoped
public class RunEpicSagaUseCase {

    private final SagaRunner runner;

    RunEpicSagaUseCase(SagaRunner runner) {
        this.runner = runner;
    }

    public Optional<SagaOutcome> handle(RunEpicSagaCommand command) {
        return runner.runEpic(command.request());
    }
}
