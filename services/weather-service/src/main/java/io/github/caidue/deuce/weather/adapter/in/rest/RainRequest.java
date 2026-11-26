package io.github.caidue.deuce.weather.adapter.in.rest;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record RainRequest(@NotNull Instant startsAt, @NotNull Instant endsAt) {}
