package io.github.caidue.deuce.lab.application.command;

import java.time.Duration;

/**
 * How long a run waits for the booking's final status and then for all services to agree, how often it asks, and
 * how long no new saga step must arrive before the run is measured, and how long a rained-out booking may take to be
 * moved indoors or cancelled. Produced from configuration by an adapter.
 */
public record RunTimings(Duration sagaTimeout, Duration settleTimeout, Duration pollInterval, Duration telemetryQuiet,
                         Duration rainTimeout) {}
