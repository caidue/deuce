package io.github.caidue.deuce.booking.application.command;

import java.time.Duration;

/** How long a rained-out booking waits for an indoor court before it is cancelled (ADR 0013). */
public record WaitlistTimings(Duration maxWait) {}
