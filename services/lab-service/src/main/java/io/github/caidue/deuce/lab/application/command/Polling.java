package io.github.caidue.deuce.lab.application.command;

import io.github.caidue.deuce.lab.application.command.port.SagaStepRepository;
import io.github.caidue.deuce.lab.domain.SagaStep;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Waiting for the services, shared by the lesson and tournament runs: ask until there is an answer, or give up. */
@ApplicationScoped
public class Polling {

    private final SagaStepRepository steps;
    private final RunTimings timings;
    private final Clock clock;

    Polling(SagaStepRepository steps, RunTimings timings, Clock clock) {
        this.steps = steps;
        this.timings = timings;
        this.clock = clock;
    }

    public <T> T await(String what, Duration timeout, Supplier<Optional<T>> probe) {
        Instant deadline = clock.instant().plus(timeout);
        while (clock.instant().isBefore(deadline)) {
            Optional<T> value = probe.get();
            if (value.isPresent()) {
                return value.get();
            }
            pause(timings.pollInterval());
        }
        throw new IllegalStateException("Gave up waiting for " + what + " after " + timeout);
    }

    /** The saga's steps once its final step arrived and nothing new came for the quiet period (at most 10 s). */
    public List<SagaStep> finalSteps(UUID sagaId, Predicate<SagaStep> isFinal) {
        Instant deadline = clock.instant().plus(Duration.ofSeconds(10));
        List<SagaStep> sagaSteps = steps.forSaga(sagaId);
        int seen = -1;
        Instant quietSince = clock.instant();
        while (clock.instant().isBefore(deadline)) {
            boolean ended = sagaSteps.stream().anyMatch(isFinal);
            if (sagaSteps.size() != seen) {
                seen = sagaSteps.size();
                quietSince = clock.instant();
            } else if (ended && !clock.instant().isBefore(quietSince.plus(timings.telemetryQuiet()))) {
                break;
            }
            pause(timings.pollInterval());
            sagaSteps = steps.forSaga(sagaId);
        }
        return sagaSteps;
    }

    public void pause(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted", e);
        }
    }
}
