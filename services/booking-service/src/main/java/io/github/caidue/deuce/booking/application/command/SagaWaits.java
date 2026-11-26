package io.github.caidue.deuce.booking.application.command;

import java.time.Duration;

/** How long the Horror Story waits for its choreography, and how often it looks. Produced from configuration. */
public record SagaWaits(Duration horrorStory, Duration poll) {}
