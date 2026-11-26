package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.SagaRunner;
import jakarta.enterprise.context.ApplicationScoped;

/** REST: start a doubles booking as a Fairy Tale saga (sync, eventual, orchestrated) without waiting (ADR 0012). */
@ApplicationScoped
public class StartFairyTaleSagaUseCase {

    private final SagaRunner runner;

    StartFairyTaleSagaUseCase(SagaRunner runner) {
        this.runner = runner;
    }

    public void handle(StartFairyTaleSagaCommand command) {
        runner.start(command.request());
    }
}
