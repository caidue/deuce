package io.github.caidue.deuce.weather.application.command;

import java.time.Instant;

public record StartRainCommand(Instant startsAt, Instant endsAt) {}
