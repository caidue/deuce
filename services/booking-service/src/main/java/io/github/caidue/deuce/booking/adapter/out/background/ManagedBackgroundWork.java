package io.github.caidue.deuce.booking.adapter.out.background;

import io.github.caidue.deuce.booking.application.command.port.BackgroundWork;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.context.ManagedExecutor;

/** Background work on Quarkus' managed executor (context propagation, shut down with the application). */
@ApplicationScoped
class ManagedBackgroundWork implements BackgroundWork {

    private final ManagedExecutor executor;

    ManagedBackgroundWork(ManagedExecutor executor) {
        this.executor = executor;
    }

    @Override
    public void run(Runnable work) {
        executor.execute(work);
    }
}
