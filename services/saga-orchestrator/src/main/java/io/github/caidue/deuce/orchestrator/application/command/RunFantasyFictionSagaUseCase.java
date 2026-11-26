package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.SagaRunner;
import io.github.caidue.deuce.orchestrator.application.saga.SagaOutcome;
import jakarta.enterprise.context.ApplicationScoped;

/** REST: run a held booking as a Fantasy Fiction saga and wait a bounded time (ADR 0012). */
@ApplicationScoped
public class RunFantasyFictionSagaUseCase {

    private final SagaRunner runner;

    RunFantasyFictionSagaUseCase(SagaRunner runner) {
        this.runner = runner;
    }

    public java.util.Optional<SagaOutcome> handle(RunFantasyFictionSagaCommand command) {
        return runner.runAsync(command.request());
    }
}
