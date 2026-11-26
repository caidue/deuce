package io.github.caidue.deuce.booking.application.command.port;

import java.time.Instant;

/** The rain booking-service has heard of (RainStarted, ADR 0013), so it can refuse outdoor courts in it. */
public interface RainForecast {

    void add(Instant from, Instant until);

    boolean rainsAt(Instant startsAt);
}
