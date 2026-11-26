package io.github.caidue.deuce.lab.application.query.view;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A run as the UI shows it. metrics and invariants are empty until the run is FINISHED. */
public record RunView(UUID id, String scenario, String sagaType, String status, Instant requestedAt, UUID bookingId,
                      Instant startedAt, Instant finishedAt, String outcome, String failureReason, String error,
                      List<InvariantView> invariants, MetricsView metrics) {

    public record InvariantView(String name, boolean holds, String detail) {}

    public record MetricsView(long latencyMillis, long inconsistencyWindowMillis, long settledAfterMillis, int steps,
                              int compensations, int services) {}
}
