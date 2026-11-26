package io.github.caidue.deuce.lab.adapter.in.scheduling;

import io.github.caidue.deuce.lab.application.command.ExecuteNextRunCommand;
import io.github.caidue.deuce.lab.application.command.ExecuteNextRunUseCase;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/** Plays queued runs one at a time. A run takes seconds, so a tick that finds the worker busy is skipped. */
@ApplicationScoped
class RunWorker {

    private final ExecuteNextRunUseCase executeNextRun;

    RunWorker(ExecuteNextRunUseCase executeNextRun) {
        this.executeNextRun = executeNextRun;
    }

    @Scheduled(every = "${deuce.lab.worker-interval:0.5s}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void playNextRun() {
        executeNextRun.handle(new ExecuteNextRunCommand());
    }
}
