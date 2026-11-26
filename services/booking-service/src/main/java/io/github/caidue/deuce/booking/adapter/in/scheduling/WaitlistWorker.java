package io.github.caidue.deuce.booking.adapter.in.scheduling;

import io.github.caidue.deuce.booking.application.command.ServeWaitlistCommand;
import io.github.caidue.deuce.booking.application.command.ServeWaitlistUseCase;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/** Serves the indoor waitlist (ADR 0013). A round that finds the previous one still running is skipped. */
@ApplicationScoped
class WaitlistWorker {

    private final ServeWaitlistUseCase serveWaitlist;

    WaitlistWorker(ServeWaitlistUseCase serveWaitlist) {
        this.serveWaitlist = serveWaitlist;
    }

    @Scheduled(every = "${deuce.booking.waitlist-interval}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void serve() {
        serveWaitlist.handle(new ServeWaitlistCommand());
    }
}
