package io.github.caidue.deuce.coaching.adapter.in.scheduling;

import io.github.caidue.deuce.coaching.application.command.ResumeCancellationsCommand;
import io.github.caidue.deuce.coaching.application.command.ResumeCancellationsUseCase;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/** Every 30 s: cancellations whose workflow did not start get it started (ADR 0021). */
@ApplicationScoped
class CancellationResumer {

    private final ResumeCancellationsUseCase resume;

    CancellationResumer(ResumeCancellationsUseCase resume) {
        this.resume = resume;
    }

    @Scheduled(every = "30s", delayed = "30s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void resumeCancellations() {
        resume.handle(new ResumeCancellationsCommand());
    }
}
