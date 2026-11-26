package io.github.caidue.deuce.lab.domain;

import java.time.Instant;
import java.util.Objects;

/** When a run's network fault was active, so a replay can show it next to the steps that happened meanwhile. */
public record FaultWindow(NetworkFault fault, Instant startedAt, Instant endedAt) {

    public FaultWindow {
        Objects.requireNonNull(fault, "fault");
        Objects.requireNonNull(startedAt, "startedAt");
        Objects.requireNonNull(endedAt, "endedAt");
        if (endedAt.isBefore(startedAt)) {
            throw new IllegalArgumentException("a fault ends after it starts");
        }
    }
}
