package io.github.caidue.deuce.lab.application.command;

import io.github.caidue.deuce.lab.application.command.port.LiveUpdates;
import io.github.caidue.deuce.lab.application.command.port.SagaStepRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/** Stores a reported saga step once (by step id) and streams it to the UI. Steps of any saga are kept. */
@ApplicationScoped
public class RecordSagaStepUseCase {

    private final SagaStepRepository steps;
    private final LiveUpdates live;

    RecordSagaStepUseCase(SagaStepRepository steps, LiveUpdates live) {
        this.steps = steps;
        this.live = live;
    }

    @Transactional
    public void handle(RecordSagaStepCommand command) {
        if (steps.addIfNew(command.step())) {
            live.step(command.step());
        }
    }
}
