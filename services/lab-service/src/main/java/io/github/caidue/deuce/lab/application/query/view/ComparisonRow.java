package io.github.caidue.deuce.lab.application.query.view;

/**
 * Finished runs of one saga variant in one scenario, aggregated: medians of the run metrics, how the bookings ended,
 * and how many runs broke at least one check (invariants or "the client's answer stays true").
 */
public record ComparisonRow(String sagaType, String scenario, int runs, long medianLatencyMillis,
                            long medianInconsistencyWindowMillis, long medianSteps, long medianCompensations,
                            int confirmed, int failed, int brokenRuns) {}
