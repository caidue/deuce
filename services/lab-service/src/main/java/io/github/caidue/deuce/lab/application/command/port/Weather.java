package io.github.caidue.deuce.lab.application.command.port;

import java.time.Instant;

/** weather-service's lab control (ADR 0013): the simulated weather over the club. */
public interface Weather {

    /** Makes it rain over the club from {@code from} until {@code until}. */
    void rain(Instant from, Instant until);
}
