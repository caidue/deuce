package io.github.caidue.deuce.lab.application.command;

import io.github.caidue.deuce.lab.application.command.port.LiveUpdates;
import io.github.caidue.deuce.lab.application.command.port.RunRepository;
import io.github.caidue.deuce.lab.domain.Run;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** Queues a run; the run worker executes queued runs one at a time ({@link ExecuteNextRunUseCase}). */
@ApplicationScoped
public class StartRunUseCase {

    private final RunRepository runs;
    private final LiveUpdates live;
    private final Clock clock;

    StartRunUseCase(RunRepository runs, LiveUpdates live, Clock clock) {
        this.runs = runs;
        this.live = live;
        this.clock = clock;
    }

    @Transactional
    public UUID handle(StartRunCommand command) {
        Run run = Run.queue(UUID.randomUUID(), command.scenario(), command.sagaType(), clock.instant());
        runs.save(run);
        live.run(run, List.of());
        return run.id();
    }
}
