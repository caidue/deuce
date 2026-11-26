package io.github.caidue.deuce.lab.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * What the lab measures per run (docs/PLAN.md §5), from the reported steps and the times the lab observed.
 *
 * @param latencyMillis             from the booking request to booking-service's final step (confirm or fail); for a
 *                                  lesson to the pivot (the charge) or its failure, when the client gets its answer
 * @param inconsistencyWindowMillis from booking-service's last final step (after rain: the move or the cancellation)
 *                                  to the last step of any participant: how long the services disagreed after the
 *                                  booking already showed its outcome; for a lesson how long the payouts came after
 * @param settledAfterMillis        from the lab seeing the final status to all invariants holding
 */
public record RunMetrics(long latencyMillis, long inconsistencyWindowMillis, long settledAfterMillis, int steps,
                         int compensations, int services) {

    public static RunMetrics of(Instant requestedAt, Instant finalStatusSeenAt, Instant settledAt, List<SagaStep> steps) {
        Instant end = steps.stream().filter(SagaStep::answersTheClient).map(SagaStep::occurredAt)
                .min(Comparator.naturalOrder()).orElse(finalStatusSeenAt);
        Instant settledEnd = steps.stream().filter(SagaStep::endsTheRain).map(SagaStep::occurredAt)
                .max(Comparator.naturalOrder()).orElse(end);
        Optional<Instant> last = steps.stream().map(SagaStep::occurredAt).max(Comparator.naturalOrder());
        long window = last.filter(settledEnd::isBefore).map(at -> Duration.between(settledEnd, at).toMillis()).orElse(0L);
        return new RunMetrics(
                Math.max(0, Duration.between(requestedAt, end).toMillis()),
                window,
                Math.max(0, Duration.between(finalStatusSeenAt, settledAt).toMillis()),
                steps.size(),
                (int) steps.stream().filter(SagaStep::compensation).count(),
                (int) steps.stream().map(SagaStep::service).distinct().count());
    }
}
