package io.github.caidue.deuce.booking.application.command;

import java.time.Instant;

/** Rain over the club from {@code from} until {@code until}. */
public record RainOutBookingsCommand(Instant from, Instant until) {}
